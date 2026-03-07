package com.modelgate.server.filter;

import com.modelgate.server.common.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * 多维度分布式限流过滤器 (order = -80)
 *
 * 使用 Redis Lua 令牌桶实现原子限流，支持多级维度：
 * - L2: 租户 RPM 限流 — rate:tenant:{tenantId}:rpm
 * - L3: API Key RPM 限流 — rate:key:{apiKeyId}:rpm
 *
 * 两级均通过才放行，任一级拒绝即返回 429。
 * 令牌桶参数来自 TenantContext（由 AuthGatewayFilter 注入）。
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    /** Redis Key TTL（秒），略大于一个填充周期，防止僵尸 Key */
    private static final int KEY_TTL_SECONDS = 120;

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final RedisScript<List> tokenBucketScript;

    public RateLimitFilter(ReactiveRedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
        // 从 classpath 加载 Lua 脚本，返回类型为 List（Lua 数组 → Java List）
        this.tokenBucketScript = RedisScript.of(
                new org.springframework.core.io.ClassPathResource("scripts/token_bucket.lua"),
                List.class
        );
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        TenantContext ctx = exchange.getAttribute(TenantContext.ATTRIBUTE_KEY);
        if (ctx == null) {
            // 未经认证的请求（公开路径），不限流
            return chain.filter(exchange);
        }

        long nowEpochSecond = Instant.now().getEpochSecond();

        // L2: 租户 RPM 限流
        int tenantRpm = ctx.getRateLimitRpm() != null ? ctx.getRateLimitRpm() : 60;
        Mono<BucketResult> tenantCheck = executeTokenBucket(
                "rate:tenant:" + ctx.getTenantId() + ":rpm",
                tenantRpm, nowEpochSecond
        );

        // L3: API Key RPM 限流
        int keyRpm = ctx.getKeyRateLimitRpm() != null ? ctx.getKeyRateLimitRpm() : 60;
        Mono<BucketResult> keyCheck = executeTokenBucket(
                "rate:key:" + ctx.getApiKeyId() + ":rpm",
                keyRpm, nowEpochSecond
        );

        // 并行执行两级限流检查
        return Mono.zip(tenantCheck, keyCheck)
                .flatMap(tuple -> {
                    BucketResult tenant = tuple.getT1();
                    BucketResult key = tuple.getT2();

                    // 取更严格的那一级作为响应头信息
                    boolean allowed = tenant.allowed && key.allowed;

                    if (!allowed) {
                        // 取被拒绝的那一级的信息
                        BucketResult rejected = !tenant.allowed ? tenant : key;
                        int limit = !tenant.allowed ? tenantRpm : keyRpm;
                        String dimension = !tenant.allowed ? "tenant" : "api_key";

                        log.info("限流触发: dimension={}, tenantId={}, keyId={}, remaining={}",
                                dimension, ctx.getTenantId(), ctx.getApiKeyId(), rejected.remaining);

                        return writeRateLimitResponse(exchange, limit, rejected.remaining,
                                rejected.retryAfterSeconds);
                    }

                    // 放行，设置限流响应头（取较低的剩余量）
                    int effectiveLimit = Math.min(tenantRpm, keyRpm);
                    int effectiveRemaining = Math.min(tenant.remaining, key.remaining);
                    exchange.getResponse().getHeaders()
                            .set("X-RateLimit-Limit", String.valueOf(effectiveLimit));
                    exchange.getResponse().getHeaders()
                            .set("X-RateLimit-Remaining", String.valueOf(effectiveRemaining));

                    return chain.filter(exchange);
                });
    }

    /**
     * 执行令牌桶 Lua 脚本
     *
     * @param redisKey Redis Key
     * @param rpm      每分钟允许的请求数（同时作为桶容量和每分钟填充量）
     * @param nowEpoch 当前时间戳（秒）
     * @return 令牌桶执行结果
     */
    private Mono<BucketResult> executeTokenBucket(String redisKey, int rpm, long nowEpoch) {
        // 填充速率 = rpm / 60（每秒填充的令牌数）
        // 使用浮点数传递，Lua 内部用 tonumber 解析
        double refillRate = rpm / 60.0;

        List<String> keys = List.of(redisKey);
        // ARGV: capacity, refill_rate, now, requested, ttl
        List<String> args = List.of(
                String.valueOf(rpm),                 // capacity = RPM
                String.valueOf(refillRate),           // refill_rate (tokens/sec)
                String.valueOf(nowEpoch),             // now
                "1",                                  // requested = 1 token per request
                String.valueOf(KEY_TTL_SECONDS)       // ttl
        );

        return redisTemplate.execute(tokenBucketScript, keys, args)
                .next()
                .map(result -> {
                    // Lua 返回 { allowed, remaining, wait_secs }
                    @SuppressWarnings("unchecked")
                    List<Long> values = (List<Long>) result;
                    return new BucketResult(
                            values.get(0) == 1L,
                            values.get(1).intValue(),
                            values.get(2).intValue()
                    );
                })
                .onErrorResume(e -> {
                    // Redis 不可用时降级放行，避免限流组件故障导致全部拒绝
                    log.error("令牌桶执行失败，降级放行: key={}", redisKey, e);
                    return Mono.just(new BucketResult(true, rpm, 0));
                });
    }

    /**
     * 写入 429 限流响应（OpenAI 兼容格式）
     */
    private Mono<Void> writeRateLimitResponse(ServerWebExchange exchange,
                                               int limit, int remaining,
                                               int retryAfterSeconds) {
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().set("X-RateLimit-Limit", String.valueOf(limit));
        exchange.getResponse().getHeaders().set("X-RateLimit-Remaining", String.valueOf(remaining));
        exchange.getResponse().getHeaders().set("Retry-After",
                String.valueOf(Math.max(1, retryAfterSeconds)));

        String body = """
                {"error":{"message":"Rate limit exceeded. Please retry after %d seconds.","type":"rate_limit_error","code":429}}"""
                .formatted(Math.max(1, retryAfterSeconds));

        DataBuffer buffer = exchange.getResponse().bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -80;
    }

    /**
     * 令牌桶执行结果
     */
    private record BucketResult(boolean allowed, int remaining, int retryAfterSeconds) {}
}
