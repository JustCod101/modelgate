package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * API Key 认证过滤器 — 过滤器链中最先执行 (order = -100)
 *
 * 认证流程：
 * 1. 从 Header 提取 API Key：Authorization: Bearer mg-xxxxxxxxxxxx
 * 2. SHA-256 哈希后先查 Redis 缓存，未命中再查 PostgreSQL
 * 3. 校验 Key 状态、过期时间、模型权限
 * 4. 将 TenantContext 注入到 ServerWebExchange 属性中
 * 5. 异步更新 Key 的最后使用时间
 */
@Component
public class AuthGatewayFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 提取 Authorization Header
        // TODO: SHA-256 哈希
        // TODO: Redis 缓存查询 → DB 回源 → 缓存回填
        // TODO: 校验 Key 状态 / 过期时间 / 模型权限
        // TODO: 注入 TenantContext 到 exchange attributes
        // TODO: 异步更新 last_used_at
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
