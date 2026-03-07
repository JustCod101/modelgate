package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 智能路由过滤器 (order = -60)
 *
 * 职责：
 * 1. 从请求体中提取目标模型名
 * 2. 调用 SmartRouter 进行路由决策
 * 3. 将 RoutingDecision 注入到 exchange 属性中
 *
 * 路由结果供后续的 CircuitBreakerFilter 和 ProxyFilter 使用
 */
@Component
public class RoutingFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 解析请求体获取 model 字段
        // TODO: 构建 RoutingRequest
        // TODO: 调用 SmartRouter.route() 获取 RoutingDecision
        // TODO: 将 RoutingDecision 存入 exchange attributes
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -60;
    }
}
