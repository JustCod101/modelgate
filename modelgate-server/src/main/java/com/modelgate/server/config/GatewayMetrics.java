package com.modelgate.server.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 网关自定义监控指标 — 基于 Micrometer，暴露给 Prometheus 采集
 *
 * 指标列表：
 * - gateway.requests.total      请求计数器（维度：tenant, model, status）
 * - gateway.tokens.prompt       输入 Token 计数器（维度：tenant, model）
 * - gateway.tokens.completion   输出 Token 计数器（维度：tenant, model）
 * - gateway.request.duration    请求延迟直方图（维度：model）
 * - gateway.ttft.duration       首 Token 延迟直方图（维度：model）
 * - gateway.cost.cents          成本累计计数器（维度：tenant, model）
 * - gateway.circuit_breaker.state 熔断器状态 gauge（维度：model, state）
 */
@Component
public class GatewayMetrics {

    private final MeterRegistry registry;

    public GatewayMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    /**
     * 记录请求计数（维度：tenant, model, status）
     */
    public void recordRequest(String tenant, String model, String status) {
        Counter.builder("gateway.requests.total")
                .tag("tenant", tenant)
                .tag("model", model)
                .tag("status", status)
                .register(registry)
                .increment();
    }

    /**
     * 记录 Token 用量
     */
    public void recordTokens(String tenant, String model, int promptTokens, int completionTokens) {
        Counter.builder("gateway.tokens.prompt")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(promptTokens);

        Counter.builder("gateway.tokens.completion")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(completionTokens);
    }

    /**
     * 记录请求延迟
     */
    public void recordLatency(String model, long latencyMs) {
        Timer.builder("gateway.request.duration")
                .tag("model", model)
                .register(registry)
                .record(Duration.ofMillis(latencyMs));
    }

    /**
     * 记录首 Token 延迟 (TTFT)
     */
    public void recordTtft(String model, long ttftMs) {
        Timer.builder("gateway.ttft.duration")
                .tag("model", model)
                .register(registry)
                .record(Duration.ofMillis(ttftMs));
    }

    /**
     * 记录成本（单位：分）
     */
    public void recordCost(String tenant, String model, int costCents) {
        Counter.builder("gateway.cost.cents")
                .tag("tenant", tenant)
                .tag("model", model)
                .register(registry)
                .increment(costCents);
    }

    /**
     * 记录熔断器状态变更
     */
    public void recordCircuitBreakerState(String model, String state) {
        Counter.builder("gateway.circuit_breaker.transitions")
                .tag("model", model)
                .tag("state", state)
                .register(registry)
                .increment();
    }
}
