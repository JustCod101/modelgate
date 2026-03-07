package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 熔断保护过滤器 (order = -40)
 *
 * 基于 Resilience4j 对每个模型实例独立熔断：
 * - 失败率 > 50% → 打开熔断器 → 30s 后半开尝试
 * - 慢调用(> 30s) > 80% → 打开熔断器
 * - 熔断打开时 → 自动路由到 Fallback 备选模型
 * - 状态变更时推送告警
 */
@Component
public class CircuitBreakerFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 从 exchange 获取 RoutingDecision
        // TODO: 获取或创建对应模型的 CircuitBreaker 实例
        // TODO: 熔断器打开时尝试 Fallback 路由
        // TODO: 包装下游调用，记录成功/失败到熔断器
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -40;
    }
}
