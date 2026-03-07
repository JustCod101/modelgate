package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.http.HttpHeaders;

/**
 * 模型适配器接口 — 适配不同提供商的 API 协议
 *
 * 对外统一暴露 OpenAI 兼容协议，对内适配各家 API 格式差异
 */
public interface ModelAdapter {

    /**
     * 该适配器支持的协议类型
     */
    String supportedProtocol();

    /**
     * 获取上游 API 端点 URL
     */
    String getEndpoint(ModelConfig model);

    /**
     * 设置上游请求头（认证、Content-Type 等）
     */
    void setHeaders(HttpHeaders headers, ModelConfig model);

    /**
     * 请求协议转换：OpenAI 格式 → 上游格式
     */
    Object convertRequest(ChatCompletionRequest request, ModelConfig model);

    /**
     * 流式请求协议转换
     */
    Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model);

    /**
     * 响应协议转换：上游格式 → OpenAI 格式
     */
    ChatCompletionResponse parseResponse(String responseBody);

    /**
     * 流式 chunk 协议转换
     */
    String convertStreamChunk(String chunk, ModelConfig model);
}
