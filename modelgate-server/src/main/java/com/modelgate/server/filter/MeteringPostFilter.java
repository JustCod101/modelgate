package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 计量后置过滤器 (order = 100)
 *
 * 在响应返回后异步执行：
 * 1. 提取响应中的 Token 用量（prompt_tokens / completion_tokens）
 * 2. 计算本次调用成本（基于模型价格配置）
 * 3. 写入请求日志缓冲区（批量异步写入 PostgreSQL）
 * 4. 更新 Redis 实时用量计数器
 * 5. 上报 Micrometer 监控指标
 */
@Component
public class MeteringPostFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 记录请求开始时间
        // TODO: chain.filter() 后通过 .then() 执行计量逻辑
        // TODO: 调用 MeteringService.record()（异步，不阻塞响应）
        // TODO: 上报 GatewayMetrics 指标
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return 100;
    }
}
