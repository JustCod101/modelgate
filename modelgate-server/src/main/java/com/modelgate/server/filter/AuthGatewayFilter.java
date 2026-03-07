package com.modelgate.server.filter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.CryptoUtils;
import com.modelgate.server.common.TenantContext;
import com.modelgate.server.domain.entity.ApiKey;
import com.modelgate.server.domain.entity.Tenant;
import com.modelgate.server.repository.ApiKeyRepository;
import com.modelgate.server.repository.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * API Key 认证过滤器 — 过滤器链中最先执行 (order = -100)
 *
 * 认证流程：
 * 1. 从 Header 提取 API Key：Authorization: Bearer mg-xxxxxxxxxxxx
 * 2. SHA-256 哈希后先查 Redis 缓存，未命中再查 PostgreSQL
 * 3. 校验 Key 状态、过期时间、模型权限
 * 4. 校验关联租户状态
 * 5. 将 TenantContext 注入到 ServerWebExchange 属性中
 * 6. 异步更新 Key 的最后使用时间
 */
@Component
public class AuthGatewayFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(AuthGatewayFilter.class);

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    /** 免认证路径前缀 */
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/actuator", "/swagger-ui", "/v3/api-docs"
    );

    /** Redis 缓存 key 前缀 */
    private static final String CACHE_KEY_PREFIX = "auth:key:";
    /** Redis 缓存 TTL */
    private static final Duration CACHE_TTL = Duration.ofMinutes(30);

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ApiKeyRepository apiKeyRepository;
    private final TenantRepository tenantRepository;
    private final ObjectMapper objectMapper;

    public AuthGatewayFilter(ReactiveRedisTemplate<String, String> redisTemplate,
                             ApiKeyRepository apiKeyRepository,
                             TenantRepository tenantRepository,
                             ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.apiKeyRepository = apiKeyRepository;
        this.tenantRepository = tenantRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();

        // 免认证路径直接放行
        if (isPublicPath(path)) {
            return chain.filter(exchange);
        }

        // 1. 提取 Authorization Header
        String authHeader = request.getHeaders().getFirst(AUTH_HEADER);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                    "Missing or invalid Authorization header");
        }

        String apiKey = authHeader.substring(BEARER_PREFIX.length()).trim();
        if (apiKey.isEmpty()) {
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                    "API key is empty");
        }

        // 2. SHA-256 哈希
        String keyHash = CryptoUtils.sha256(apiKey);

        // 3. 查缓存 → 回源 DB → 校验 → 注入上下文
        return loadTenantContext(keyHash)
                .flatMap(ctx -> validateAndContinue(exchange, chain, ctx))
                .switchIfEmpty(writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                        "Invalid API key"));
    }

    /**
     * 加载 TenantContext：先查 Redis 缓存，未命中查 DB 并回填缓存
     */
    private Mono<TenantContext> loadTenantContext(String keyHash) {
        String cacheKey = CACHE_KEY_PREFIX + keyHash;

        return redisTemplate.opsForValue().get(cacheKey)
                .flatMap(this::deserializeContext)
                .switchIfEmpty(
                        loadFromDbAndCache(keyHash, cacheKey)
                );
    }

    /**
     * 从 DB 加载 ApiKey + Tenant，组装 TenantContext 并回填 Redis 缓存
     */
    private Mono<TenantContext> loadFromDbAndCache(String keyHash, String cacheKey) {
        return apiKeyRepository.findByKeyHash(keyHash)
                .flatMap(apiKey -> tenantRepository.findById(apiKey.getTenantId())
                        .map(tenant -> buildTenantContext(apiKey, tenant))
                )
                .flatMap(ctx -> {
                    // 序列化后写入 Redis 缓存
                    return serializeContext(ctx)
                            .flatMap(json -> redisTemplate.opsForValue()
                                    .set(cacheKey, json, CACHE_TTL)
                                    .thenReturn(ctx)
                            );
                });
    }

    /**
     * 校验 TenantContext 合法性，通过后注入到 exchange 并继续过滤器链
     */
    private Mono<Void> validateAndContinue(ServerWebExchange exchange,
                                            GatewayFilterChain chain,
                                            TenantContext ctx) {
        // 3a. 校验 Key 状态
        if (!"ACTIVE".equals(ctx.getKeyStatus())) {
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                    "API key is " + ctx.getKeyStatus());
        }

        // 3b. 校验租户状态
        if (!"ACTIVE".equals(ctx.getTenantStatus())) {
            return writeErrorResponse(exchange, HttpStatus.FORBIDDEN,
                    "Tenant is " + ctx.getTenantStatus());
        }

        // 3c. 校验过期时间
        if (ctx.getExpiresAt() != null && Instant.now().isAfter(ctx.getExpiresAt())) {
            return writeErrorResponse(exchange, HttpStatus.UNAUTHORIZED,
                    "API key expired");
        }

        // 4. 注入 TenantContext 到 exchange attributes
        exchange.getAttributes().put(TenantContext.ATTRIBUTE_KEY, ctx);

        // 5. 异步更新 last_used_at（fire-and-forget，不阻塞请求）
        apiKeyRepository.updateLastUsed(ctx.getApiKeyId())
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe(
                        updated -> {},
                        err -> log.warn("更新 API Key 最后使用时间失败: keyId={}", ctx.getApiKeyId(), err)
                );

        return chain.filter(exchange);
    }

    // ========================= 辅助方法 =========================

    /**
     * 从 ApiKey + Tenant 构建 TenantContext
     */
    private TenantContext buildTenantContext(ApiKey apiKey, Tenant tenant) {
        TenantContext ctx = new TenantContext();
        ctx.setTenantId(tenant.getId());
        ctx.setTenantName(tenant.getName());
        ctx.setTenantStatus(tenant.getStatus());
        ctx.setApiKeyId(apiKey.getId());
        ctx.setKeyStatus(apiKey.getStatus());
        ctx.setExpiresAt(apiKey.getExpiresAt());
        ctx.setPermissions(parseJsonList(apiKey.getPermissions()));
        ctx.setAllowedModels(parseJsonList(apiKey.getAllowedModels()));
        ctx.setRateLimitRpm(apiKey.getRateLimitRpm());
        ctx.setRateLimitTpm(apiKey.getRateLimitTpm());
        ctx.setKeyRateLimitRpm(apiKey.getRateLimitRpm());
        return ctx;
    }

    /**
     * 解析 JSON 字符串列表，如 ["chat","embedding"]
     */
    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("解析 JSON 列表失败: {}", json, e);
            return null;
        }
    }

    private Mono<String> serializeContext(TenantContext ctx) {
        return Mono.fromCallable(() -> objectMapper.writeValueAsString(ctx));
    }

    private Mono<TenantContext> deserializeContext(String json) {
        return Mono.fromCallable(() -> objectMapper.readValue(json, TenantContext.class));
    }

    /**
     * 判断是否为免认证路径
     */
    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(path::startsWith);
    }

    /**
     * 写入 OpenAI 兼容格式的错误响应
     */
    private Mono<Void> writeErrorResponse(ServerWebExchange exchange,
                                           HttpStatus status,
                                           String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String errorType = switch (status) {
            case UNAUTHORIZED -> "authentication_error";
            case FORBIDDEN -> "permission_error";
            case TOO_MANY_REQUESTS -> "rate_limit_error";
            default -> "api_error";
        };

        String body = """
                {"error":{"message":"%s","type":"%s","code":%d}}"""
                .formatted(message, errorType, status.value());

        DataBuffer buffer = exchange.getResponse().bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
