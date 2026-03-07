package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * vLLM / Ollama 本地模型适配器
 *
 * vLLM 和 Ollama 均提供 OpenAI 兼容接口，
 * 此适配器继承 OpenAI 适配逻辑，仅需调整端点地址和部分参数
 */
@Component
public class VLLMAdapter implements ModelAdapter {

    @Override
    public String supportedProtocol() {
        return "CUSTOM";
    }

    @Override
    public String getEndpoint(ModelConfig model) {
        // TODO: 拼接本地模型服务端点
        return null;
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelConfig model) {
        // TODO: 本地服务一般无需认证，仅设置 Content-Type
    }

    @Override
    public Object convertRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 基本透传，替换 model 为 upstream_model
        return null;
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 同上
        return null;
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        // TODO: OpenAI 兼容格式，直接反序列化
        return null;
    }

    @Override
    public String convertStreamChunk(String chunk, ModelConfig model) {
        // TODO: 直接透传
        return chunk;
    }
}
