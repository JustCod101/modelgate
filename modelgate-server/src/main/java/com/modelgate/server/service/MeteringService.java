package com.modelgate.server.service;

import com.modelgate.server.config.GatewayMetrics;
import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RequestLog;
import com.modelgate.server.repository.RequestLogRepository;
import com.modelgate.server.router.RoutingDecision;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Token 计量与成本计算服务
 *
 * 设计要点：
 * 1. 异步写入，不阻塞请求响应
 * 2. 使用 Reactor Sinks 缓冲，批量聚合写入 PostgreSQL（每 5s 或满 100 条）
 * 3. 实时更新 Redis 用量计数器（供限流和看板使用）
 * 4. 上报 Micrometer 监控指标
 *
 * Redis 计数器 Key 设计：
 * - usage:tokens:{tenantId}:{yyyy-MM-dd}  → Hash(prompt/completion/total)
 * - usage:cost:{tenantId}:{yyyy-MM-dd}    → 当日成本（分）
 * - usage:requests:{tenantId}:{yyyy-MM-dd} → 当日请求数
 *
 * 成本计算公式（单位：分）：
 *   cost = prompt_tokens * input_price_per_mtok / 1_000_000
 *        + completion_tokens * output_price_per_mtok / 1_000_000
 */
@Service
public class MeteringService {

    private static final Logger log = LoggerFactory.getLogger(MeteringService.class);

    /** 批量写入缓冲大小 */
    private static final int BUFFER_SIZE = 100;
    /** 批量写入超时 */
    private static final Duration BUFFER_TIMEOUT = Duration.ofSeconds(5);
    /** Redis 用量计数器过期时间 */
    private static final Duration USAGE_KEY_TTL = Duration.ofDays(35);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final RequestLogRepository requestLogRepository;
    private final GatewayMetrics metrics;

    /** 异步写入缓冲 Sink */
    private final Sinks.Many<RequestLog> logSink = Sinks.many().multicast().onBackpressureBuffer(1024);

    public MeteringService(ReactiveRedisTemplate<String, String> redisTemplate,
                           RequestLogRepository requestLogRepository,
                           GatewayMetrics metrics) {
        this.redisTemplate = redisTemplate;
        this.requestLogRepository = requestLogRepository;
        this.metrics = metrics;
    }

    /**
     * 初始化批量写入管道
     * bufferTimeout: 每 100 条或每 5 秒刷写一次
     */
    @PostConstruct
    public void init() {
        logSink.asFlux()
                .bufferTimeout(BUFFER_SIZE, BUFFER_TIMEOUT)
                .flatMap(batch -> {
                    log.debug("批量写入请求日志 count={}", batch.size());
                    return requestLogRepository.saveAll(batch)
                            .then()
                            .onErrorResume(e -> {
                                log.error("批量写入请求日志失败 count={}: {}",
                                        batch.size(), e.getMessage());
                                return Mono.empty();
                            });
                })
                .subscribe();
    }

    /**
     * 非流式请求计量
     */
    public Mono<Void> record(ChatCompletionRequest request,
                              ChatCompletionResponse response,
                              RoutingDecision decision,
                              long latencyMs) {
        ModelConfig model = decision.getModel();
        int promptTokens = 0;
        int completionTokens = 0;

        // 从响应中提取 Token 用量
        if (response.getUsage() != null) {
            promptTokens = response.getUsage().getPromptTokens() != null
                    ? response.getUsage().getPromptTokens() : 0;
            completionTokens = response.getUsage().getCompletionTokens() != null
                    ? response.getUsage().getCompletionTokens() : 0;
        }

        int costCents = calculateCost(promptTokens, completionTokens, model);

        // 构建请求日志实体
        RequestLog logEntry = RequestLog.builder()
                .requestId(UUID.randomUUID().toString())
                .tenantId(decision.getTenantId())
                .apiKeyId(decision.getApiKeyId())
                .requestedModel(request.getModel())
                .actualModelId(model.getId())
                .actualProvider(model.getProviderId() != null ? model.getProviderId().toString() : null)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .totalTokens(promptTokens + completionTokens)
                .costCents(costCents)
                .totalLatencyMs((int) latencyMs)
                .statusCode(200)
                .routingRuleId(decision.getRuleId())
                .isFallback(decision.isFallback())
                .isCached(false)
                .isStream(false)
                .createdAt(Instant.now())
                .build();

        // 推入异步批量写入缓冲
        logSink.tryEmitNext(logEntry);

        String tenantId = decision.getTenantId() != null ? decision.getTenantId().toString() : "unknown";
        String modelName = model.getModelName();

        // 上报 Micrometer 指标
        metrics.recordRequest(tenantId, modelName, "200");
        metrics.recordTokens(tenantId, modelName, promptTokens, completionTokens);
        metrics.recordLatency(modelName, latencyMs);
        metrics.recordCost(tenantId, modelName, costCents);

        // 实时更新 Redis 用量计数器
        return updateRedisUsage(tenantId, promptTokens, completionTokens, costCents);
    }

    /**
     * 流式请求计量（流结束后调用）
     */
    public Mono<Void> recordStream(ChatCompletionRequest request,
                                    RoutingDecision decision,
                                    int promptTokens,
                                    int completionTokens,
                                    long ttftMs,
                                    long totalLatencyMs) {
        ModelConfig model = decision.getModel();
        int costCents = calculateCost(promptTokens, completionTokens, model);

        RequestLog logEntry = RequestLog.builder()
                .requestId(UUID.randomUUID().toString())
                .tenantId(decision.getTenantId())
                .apiKeyId(decision.getApiKeyId())
                .requestedModel(request.getModel())
                .actualModelId(model.getId())
                .actualProvider(model.getProviderId() != null ? model.getProviderId().toString() : null)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .totalTokens(promptTokens + completionTokens)
                .costCents(costCents)
                .ttftMs((int) ttftMs)
                .totalLatencyMs((int) totalLatencyMs)
                .statusCode(200)
                .routingRuleId(decision.getRuleId())
                .isFallback(decision.isFallback())
                .isCached(false)
                .isStream(true)
                .createdAt(Instant.now())
                .build();

        logSink.tryEmitNext(logEntry);

        String tenantId = decision.getTenantId() != null ? decision.getTenantId().toString() : "unknown";
        String modelName = model.getModelName();

        metrics.recordRequest(tenantId, modelName, "200");
        metrics.recordTokens(tenantId, modelName, promptTokens, completionTokens);
        metrics.recordLatency(modelName, totalLatencyMs);
        metrics.recordTtft(modelName, ttftMs);
        metrics.recordCost(tenantId, modelName, costCents);

        return updateRedisUsage(tenantId, promptTokens, completionTokens, costCents);
    }

    /**
     * 成本计算（单位：分）
     *
     * cost = prompt_tokens * input_price / 1_000_000 + completion_tokens * output_price / 1_000_000
     * 其中 price 已经是「每百万 Token 的分数」
     */
    private int calculateCost(int promptTokens, int completionTokens, ModelConfig model) {
        int inputPrice = model.getInputPricePerMtok() != null ? model.getInputPricePerMtok() : 0;
        int outputPrice = model.getOutputPricePerMtok() != null ? model.getOutputPricePerMtok() : 0;

        long costMicro = (long) promptTokens * inputPrice + (long) completionTokens * outputPrice;
        return (int) (costMicro / 1_000_000);
    }

    /**
     * 实时更新 Redis 用量计数器
     *
     * Key 格式：usage:{type}:{tenantId}:{yyyy-MM-dd}
     */
    private Mono<Void> updateRedisUsage(String tenantId, int promptTokens,
                                         int completionTokens, int costCents) {
        String today = LocalDate.now(ZoneId.of("Asia/Shanghai")).format(DATE_FMT);

        String tokenKey = "usage:tokens:" + tenantId + ":" + today;
        String costKey = "usage:cost:" + tenantId + ":" + today;
        String requestKey = "usage:requests:" + tenantId + ":" + today;

        return Mono.when(
                // Token 用量 Hash
                redisTemplate.opsForHash().increment(tokenKey, "prompt", promptTokens),
                redisTemplate.opsForHash().increment(tokenKey, "completion", completionTokens),
                redisTemplate.opsForHash().increment(tokenKey, "total", promptTokens + completionTokens),
                redisTemplate.expire(tokenKey, USAGE_KEY_TTL),
                // 成本计数器
                redisTemplate.opsForValue().increment(costKey, costCents),
                redisTemplate.expire(costKey, USAGE_KEY_TTL),
                // 请求数计数器
                redisTemplate.opsForValue().increment(requestKey),
                redisTemplate.expire(requestKey, USAGE_KEY_TTL)
        ).onErrorResume(e -> {
            log.warn("更新 Redis 用量计数器失败: {}", e.getMessage());
            return Mono.empty();
        });
    }
}
