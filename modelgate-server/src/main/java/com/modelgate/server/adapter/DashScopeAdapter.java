package com.modelgate.server.adapter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 通义千问（DashScope）适配器
 *
 * DashScope API 与 OpenAI 格式的主要差异：
 * - 端点路径：/api/v1/services/aigc/text-generation/generation
 * - 认证头：Authorization: Bearer <api-key>
 * - 流式请求头：X-DashScope-SSE: enable
 * - 请求体结构：model + input.messages + parameters
 * - 响应体结构：output.choices / output.text + usage
 * - 流式 chunk：id/event/data 格式，需转换为 OpenAI 格式
 */
@Component
public class DashScopeAdapter implements ModelAdapter {

    private static final Logger log = LoggerFactory.getLogger(DashScopeAdapter.class);

    private final ObjectMapper objectMapper;

    public DashScopeAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String supportedProtocol() {
        return "DASHSCOPE";
    }

    @Override
    public String getChatEndpoint(ModelProvider provider, ModelConfig model) {
        String baseUrl = provider.getBaseUrl().replaceAll("/+$", "");
        // DashScope 兼容 OpenAI 格式的端点
        return baseUrl + "/compatible-mode/v1/chat/completions";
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
        return buildDashScopeBody(request, model, false);
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        return buildDashScopeBody(request, model, true);
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        try {
            // DashScope 兼容模式直接返回 OpenAI 格式
            return objectMapper.readValue(responseBody, ChatCompletionResponse.class);
        } catch (JsonProcessingException e) {
            log.error("解析 DashScope 响应失败: {}", responseBody, e);
            throw new RuntimeException("解析上游响应失败", e);
        }
    }

    @Override
    public String convertStreamChunk(String dataLine, ModelConfig model) {
        // DashScope 兼容模式的 SSE 直接透传
        return dataLine;
    }

    /**
     * 构建 DashScope 请求体
     *
     * DashScope 兼容模式使用与 OpenAI 相同的请求结构，
     * 仅替换 model 为上游模型名
     */
    private Map<String, Object> buildDashScopeBody(ChatCompletionRequest request,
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

        // DashScope 特有：启用增量输出（流式时每次只返回增量内容）
        if (stream) {
            body.put("stream_options", Map.of("include_usage", true));
        }

        return body;
    }
}
