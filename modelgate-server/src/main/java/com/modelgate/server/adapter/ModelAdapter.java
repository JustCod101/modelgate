package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import org.springframework.http.HttpHeaders;

/**
 * 模型适配器接口 — 适配不同提供商的 API 协议
 *
 * 对外统一暴露 OpenAI 兼容协议，对内适配各家 API 格式差异。
 * 每个适配器负责：请求协议转换、响应协议转换、流式 chunk 转换。
 */
public interface ModelAdapter {

    /** 该适配器支持的协议类型 */
    String supportedProtocol();

    /** 获取上游 API 端点 URL */
    String getChatEndpoint(ModelProvider provider, ModelConfig model);

    /** 设置上游请求头（认证、Content-Type 等） */
    void setHeaders(HttpHeaders headers, ModelProvider provider, ModelConfig model);

    /** 请求协议转换：OpenAI 格式 → 上游格式（非流式） */
    Object convertRequest(ChatCompletionRequest request, ModelConfig model);

    /** 请求协议转换：OpenAI 格式 → 上游格式（流式） */
    Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model);

    /** 响应协议转换：上游 JSON 字符串 → OpenAI ChatCompletionResponse */
    ChatCompletionResponse parseResponse(String responseBody);

    /**
     * 流式 chunk 协议转换：上游 SSE data 行 → OpenAI 格式 data 行
     *
     * @param dataLine SSE data 行内容（已去除 "data: " 前缀）
     * @param model    模型配置
     * @return 转换后的 OpenAI 格式 JSON，null 表示跳过该 chunk
     */
    String convertStreamChunk(String dataLine, ModelConfig model);

    /**
     * 判断 SSE data 行是否为流结束标记
     */
    default boolean isStreamDone(String dataLine) {
        return "[DONE]".equals(dataLine);
    }
}
