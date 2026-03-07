package com.modelgate.server.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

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

    // TODO: recordRequest(tenant, model, status) — Counter
    // TODO: recordTokens(tenant, model, promptTokens, completionTokens) — Counter
    // TODO: recordLatency(model, latencyMs) — Timer
    // TODO: recordTtft(model, ttftMs) — Timer
    // TODO: recordCost(tenant, model, costCents) — Counter
    // TODO: recordCircuitBreakerState(model, state) — Gauge
}
