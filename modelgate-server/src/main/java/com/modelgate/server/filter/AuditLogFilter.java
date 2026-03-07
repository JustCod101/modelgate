package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 审计日志过滤器 (order = 200) — 过滤器链中最后执行
 *
 * 记录完整的请求审计信息：
 * - 请求来源 IP、User-Agent
 * - 请求/响应摘要（不记录完整 prompt 内容，保护隐私）
 * - 路由决策结果
 * - 异常信息
 */
@Component
public class AuditLogFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 记录请求开始信息（IP、UA、请求模型）
        // TODO: chain.filter() 后记录响应状态和耗时
        // TODO: 异步写入审计日志
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return 200;
    }
}
