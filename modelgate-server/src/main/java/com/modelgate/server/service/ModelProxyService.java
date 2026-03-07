package com.modelgate.server.service;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.router.RoutingDecision;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 模型代理服务 — 核心转发逻辑，负责协议转换 + SSE 流式透传
 *
 * 职责：
 * 1. 根据 RoutingDecision 选取对应 ModelAdapter
 * 2. 将统一 OpenAI 请求转换为上游提供商格式
 * 3. 通过 WebClient 发起非阻塞调用
 * 4. 将上游响应转回 OpenAI 格式返回
 * 5. 异步触发计量（MeteringService）
 * 6. 超时控制 + 指数退避重试
 */
@Service
public class ModelProxyService {

    // TODO: 注入 WebClient.Builder
    // TODO: 注入 ModelAdapterFactory
    // TODO: 注入 MeteringService

    /**
     * 非流式 Chat 请求
     */
    public Mono<ChatCompletionResponse> chat(ChatCompletionRequest request,
                                              RoutingDecision decision) {
        // TODO: 获取适配器 adapter = adapterFactory.getAdapter(protocolType)
        // TODO: 请求协议转换 adapter.convertRequest()
        // TODO: WebClient POST 发起上游调用
        // TODO: 设置 per-model 超时 timeout(Duration.ofMillis(model.getDefaultTimeoutMs()))
        // TODO: 响应协议转换 adapter.parseResponse()
        // TODO: 异步计量 meteringService.record()
        // TODO: 指数退避重试（仅重试 5xx / 超时等可重试错误）
        return Mono.empty();
    }

    /**
     * SSE 流式 Chat 请求
     *
     * 关键点：
     * - 记录首 Token 延迟 (TTFT)
     * - 逐 chunk 协议转换并透传
     * - 流结束后异步计量
     */
    public Flux<ServerSentEvent<String>> streamChat(ChatCompletionRequest request,
                                                     RoutingDecision decision) {
        // TODO: 获取适配器
        // TODO: 请求协议转换 adapter.convertStreamRequest()
        // TODO: WebClient POST → bodyToFlux(String.class)
        // TODO: 过滤 "data: [DONE]" 终止行
        // TODO: 记录 TTFT（首 chunk 到达时间）
        // TODO: 逐 chunk 调用 adapter.convertStreamChunk()
        // TODO: 包装为 ServerSentEvent
        // TODO: 追加 [DONE] 终止事件
        // TODO: doOnComplete() 异步计量
        return Flux.empty();
    }
}
