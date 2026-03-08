package com.modelgate.server.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * vLLM / Ollama 本地模型适配器
 *
 * vLLM 和 Ollama 均提供 OpenAI 兼容接口，
 * 继承 OpenAIAdapter 复用大部分逻辑，仅覆盖：
 * - 协议类型标识
 * - 端点路径（可能无 /v1 前缀）
 * - 认证头（本地服务一般无需认证）
 */
@Component
public class VLLMAdapter extends OpenAIAdapter {

    public VLLMAdapter(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Override
    public String supportedProtocol() {
        return "CUSTOM";
    }

    @Override
    public String getChatEndpoint(ModelProvider provider, ModelConfig model) {
        String baseUrl = provider.getBaseUrl().replaceAll("/+$", "");
        // vLLM 默认使用 /v1/chat/completions，Ollama 也支持此路径
        return baseUrl + "/v1/chat/completions";
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelProvider provider, ModelConfig model) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        // 本地服务如有 API Key 也支持认证
        if (provider.getApiKeyEncrypted() != null && !provider.getApiKeyEncrypted().isBlank()) {
            headers.setBearerAuth(provider.getApiKeyEncrypted());
        }
    }
}
