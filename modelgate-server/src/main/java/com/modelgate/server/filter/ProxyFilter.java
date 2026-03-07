package com.modelgate.server.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 模型代理过滤器 (order = -20)
 *
 * 核心转发逻辑：
 * 1. 根据 RoutingDecision 获取目标模型的 Adapter
 * 2. 协议转换：将统一 OpenAI 格式转换为上游提供商格式
 * 3. 通过 WebClient 发起非阻塞请求
 * 4. 区分流式(SSE)/非流式请求，分别处理
 * 5. 响应协议转换：将上游格式统一转回 OpenAI 格式
 * 6. 支持超时控制和指数退避重试
 */
@Component
public class ProxyFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // TODO: 判断 stream = true/false
        // TODO: 非流式：调用 ModelProxyService.chat()
        // TODO: 流式：调用 ModelProxyService.streamChat()，写入 SSE 响应
        // TODO: 超时控制（per-model timeout）
        // TODO: 重试策略（指数退避，仅重试可重试错误）
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -20;
    }
}
