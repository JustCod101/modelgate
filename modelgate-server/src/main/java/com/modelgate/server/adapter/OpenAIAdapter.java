package com.modelgate.server.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.CryptoUtils;
import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OpenAI 适配器 — 适配 OpenAI 官方 API 和所有 OpenAI 兼容接口
 *
 * 由于网关对外本身使用 OpenAI 协议，此适配器的转换逻辑最简单：
 * - 请求：替换 model 字段为 upstream_model，其余透传
 * - 响应：直接反序列化为 ChatCompletionResponse
 * - 流式 chunk：直接透传（已是 OpenAI 格式）
 */
@Component
public class OpenAIAdapter implements ModelAdapter {

    private static final Logger log = LoggerFactory.getLogger(OpenAIAdapter.class);

    private final ObjectMapper objectMapper;

    public OpenAIAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String supportedProtocol() {
        return "OPENAI_COMPATIBLE";
    }

    @Override
    public String getChatEndpoint(ModelProvider provider, ModelConfig model) {
        String baseUrl = provider.getBaseUrl().replaceAll("/+$", "");
        return baseUrl + "/v1/chat/completions";
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelProvider provider, ModelConfig model) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (provider.getApiKeyEncrypted() != null && !provider.getApiKeyEncrypted().isBlank()) {
            headers.setBearerAuth(provider.getApiKeyEncrypted());
        }
    }

    @Override
    public Object convertRequest(ChatCompletionRequest request, ModelConfig model) {
        return buildUpstreamBody(request, model, false);
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        return buildUpstreamBody(request, model, true);
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        try {
            return objectMapper.readValue(responseBody, ChatCompletionResponse.class);
        } catch (JsonProcessingException e) {
            log.error("解析 OpenAI 响应失败: {}", responseBody, e);
            throw new RuntimeException("解析上游响应失败", e);
        }
    }

    @Override
    public String convertStreamChunk(String dataLine, ModelConfig model) {
        // OpenAI 格式直接透传
        return dataLine;
    }

    /**
     * 构建上游请求体：替换 model 为 upstream_model
     */
    protected Map<String, Object> buildUpstreamBody(ChatCompletionRequest request,
                                                     ModelConfig model,
                                                     boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model.getUpstreamModel());
        body.put("messages", request.getMessages());
        body.put("stream", stream);

        if (request.getTemperature() != null) body.put("temperature", request.getTemperature());
        if (request.getTopP() != null) body.put("top_p", request.getTopP());
        if (request.getMaxTokens() != null) body.put("max_tokens", request.getMaxTokens());
        if (request.getStop() != null) body.put("stop", request.getStop());

        return body;
    }
}
