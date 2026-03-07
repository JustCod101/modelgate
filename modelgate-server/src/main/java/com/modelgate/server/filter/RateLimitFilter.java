package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 多维度分布式限流过滤器 (order = -80)
 *
 * 限流维度（由 Redis Lua 令牌桶原子操作实现）：
 * - L1: 全局限流 — 保护网关自身（总 QPS 上限）
 * - L2: 租户限流 — 按 tenant_id 限流（RPM + TPM）
 * - L3: API Key 限流 — 按单个 Key 限流
 * - L4: 模型限流 — 保护上游模型（最大并发数）
 *
 * 被限流时返回 HTTP 429 + Retry-After Header
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 从 exchange 获取 TenantContext
        // TODO: 执行多级令牌桶检查（Redis Lua 脚本）
        // TODO: 限流拒绝时返回 429 + OpenAI 兼容错误体
        // TODO: 设置 X-RateLimit-Limit / X-RateLimit-Remaining 响应头
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -80;
    }
}
