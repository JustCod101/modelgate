package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * OpenAI 适配器 — 同时适配 OpenAI 官方 API 和 OpenAI 兼容接口（vLLM / Ollama 等）
 *
 * 由于网关对外本身使用 OpenAI 协议，此适配器的转换逻辑最简单，
 * 主要工作是替换 model 字段为 upstream_model
 */
@Component
public class OpenAIAdapter implements ModelAdapter {

    @Override
    public String supportedProtocol() {
        return "OPENAI_COMPATIBLE";
    }

    @Override
    public String getEndpoint(ModelConfig model) {
        // TODO: 拼接 provider.baseUrl + "/v1/chat/completions"
        return null;
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelConfig model) {
        // TODO: 设置 Authorization: Bearer <provider_api_key>
        // TODO: 设置 Content-Type: application/json
    }

    @Override
    public Object convertRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 替换 model 为 upstream_model，其余字段直接透传
        return null;
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 同上，并确保 stream=true
        return null;
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        // TODO: JSON 反序列化为 ChatCompletionResponse
        return null;
    }

    @Override
    public String convertStreamChunk(String chunk, ModelConfig model) {
        // TODO: 直接透传（已是 OpenAI 格式）
        return chunk;
    }
}
