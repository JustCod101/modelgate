package com.modelgate.server.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 网关自定义监控指标 — 基于 Micrometer，暴露给 Prometheus 采集
 *
 * 指标列表：
 * - gateway_requests_total              请求计数器（维度：tenant, model, status）
 * - gateway_tokens_prompt_total         输入 Token 计数器（维度：tenant, model）
 * - gateway_tokens_completion_total     输出 Token 计数器（维度：tenant, model）
 * - gateway_request_duration_seconds    请求延迟直方图（维度：model, stream）
 * - gateway_ttft_duration_seconds       首 Token 延迟直方图（维度：model）
 * - gateway_cost_cents_total            成本累计计数器（维度：tenant, model）
 * - gateway_circuit_breaker_transitions 熔断器状态变更计数（维度：model, state）
 * - gateway_active_requests             当前活跃请求数 Gauge（维度：model）
 * - gateway_upstream_errors_total       上游错误计数（维度：model, error_type）
 * - gateway_tokens_per_request          单次请求 Token 分布（维度：model）
 */
@Component
public class GatewayMetrics {

    private final MeterRegistry registry;

    /** 活跃请求数 Gauge：model → AtomicInteger */
    private final ConcurrentMap<String, AtomicInteger> activeRequests = new ConcurrentHashMap<>();

    public GatewayMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    // ==================== 请求计数 ====================

    /**
     * 记录请求计数（维度：tenant, model, status）
     */
    public void recordRequest(String tenant, String model, String status) {
        Counter.builder("gateway.requests")
                .description("Total gateway requests")
                .tag("tenant", tenant)
                .tag("model", model)
                .tag("status", status)
                .register(registry)
                .increment();
    }

    // ==================== Token 用量 ====================

    /**
     * 记录 Token 用量
     */
    public void recordTokens(String tenant, String model, int promptTokens, int completionTokens) {
        Counter.builder("gateway.tokens.prompt")
                .description("Total prompt tokens consumed")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(promptTokens);

        Counter.builder("gateway.tokens.completion")
                .description("Total completion tokens generated")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(completionTokens);

        // 单次请求 Token 分布
        DistributionSummary.builder("gateway.tokens.per.request")
                .description("Token count distribution per request")
                .tag("model", model)
                .publishPercentiles(0.5, 0.9, 0.99)
                .register(registry)
                .record(promptTokens + completionTokens);
    }

    // ==================== 延迟指标 ====================

    /**
     * 记录请求延迟（含流式/非流式维度）
     */
    public void recordLatency(String model, long latencyMs) {
        recordLatency(model, latencyMs, false);
    }

    public void recordLatency(String model, long latencyMs, boolean stream) {
        Timer.builder("gateway.request.duration")
                .description("Request latency in seconds")
                .tag("model", model)
                .tag("stream", String.valueOf(stream))
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .register(registry)
                .record(Duration.ofMillis(latencyMs));
    }

    /**
     * 记录首 Token 延迟 (TTFT)
     */
    public void recordTtft(String model, long ttftMs) {
        Timer.builder("gateway.ttft.duration")
                .description("Time to First Token in seconds")
                .tag("model", model)
                .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                .register(registry)
                .record(Duration.ofMillis(ttftMs));
    }

    // ==================== 成本指标 ====================

    /**
     * 记录成本（单位：分）
     */
    public void recordCost(String tenant, String model, int costCents) {
        Counter.builder("gateway.cost.cents")
                .description("Total cost in cents")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(costCents);
    }

    // ==================== 熔断器指标 ====================

    /**
     * 记录熔断器状态变更
     */
    public void recordCircuitBreakerState(String model, String state) {
        Counter.builder("gateway.circuit.breaker.transitions")
                .description("Circuit breaker state transitions")
                .tag("model", model)
                .tag("state", state)
                .register(registry)
                .increment();
    }

    // ==================== 活跃请求 Gauge ====================

    /**
     * 增加活跃请求数
     */
    public void incrementActiveRequests(String model) {
        getOrCreateActiveGauge(model).incrementAndGet();
    }

    /**
     * 减少活跃请求数
     */
    public void decrementActiveRequests(String model) {
        getOrCreateActiveGauge(model).decrementAndGet();
    }

    private AtomicInteger getOrCreateActiveGauge(String model) {
        return activeRequests.computeIfAbsent(model, m -> {
            AtomicInteger gauge = new AtomicInteger(0);
            Gauge.builder("gateway.active.requests", gauge, AtomicInteger::get)
                    .description("Current active requests")
                    .tag("model", m)
                    .register(registry);
            return gauge;
        });
    }

    // ==================== 上游错误 ====================

    /**
     * 记录上游错误
     */
    public void recordUpstreamError(String model, String errorType) {
        Counter.builder("gateway.upstream.errors")
                .description("Upstream provider errors")
                .tag("model", model)
                .tag("error_type", errorType)
                .register(registry)
                .increment();
    }
}
