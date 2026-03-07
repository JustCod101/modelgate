package com.modelgate.server.service;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.router.RoutingDecision;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Token 计量与成本计算服务
 *
 * 设计要点：
 * 1. 异步写入，不阻塞请求响应
 * 2. 使用 Reactor Sinks 缓冲，批量聚合写入 PostgreSQL（每 5s 或满 100 条）
 * 3. 实时更新 Redis 用量计数器（供限流和看板使用）
 * 4. 上报 Micrometer 监控指标
 *
 * 成本计算公式：
 *   cost = prompt_tokens * input_price_per_mtok / 1_000_000
 *        + completion_tokens * output_price_per_mtok / 1_000_000
 */
@Service
public class MeteringService {

    // TODO: 注入 ReactiveRedisTemplate
    // TODO: 注入 RequestLogRepository
    // TODO: 注入 GatewayMetrics

    // TODO: 创建 Sinks.Many<RequestLog> 批量写入缓冲
    // TODO: @PostConstruct 初始化 bufferTimeout(100, 5s) 批量写入管道

    /**
     * 非流式请求计量
     */
    public Mono<Void> record(ChatCompletionRequest request,
                              ChatCompletionResponse response,
                              RoutingDecision decision,
                              long latencyMs) {
        // TODO: 从 response.usage 提取 Token 用量
        // TODO: 计算成本 calculateCost()
        // TODO: 构建 RequestLog 实体
        // TODO: 推入批量写入缓冲 logSink.tryEmitNext()
        // TODO: 实时更新 Redis 用量计数器（hash increment）
        // TODO: 上报 Micrometer 指标
        return Mono.empty();
    }

    /**
     * 流式请求计量（流结束后调用）
     */
    public Mono<Void> recordStream(ChatCompletionRequest request,
                                    RoutingDecision decision,
                                    int estimatedTokens,
                                    long ttftMs,
                                    long totalLatencyMs) {
        // TODO: 流式请求的 Token 需要估算或从最后一个 chunk 获取
        // TODO: 其余逻辑同 record()
        return Mono.empty();
    }
}
