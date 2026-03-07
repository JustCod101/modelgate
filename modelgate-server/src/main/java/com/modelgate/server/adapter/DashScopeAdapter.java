package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * 通义千问（DashScope）适配器
 *
 * DashScope API 与 OpenAI 格式的主要差异：
 * - 端点路径不同
 * - 认证头：Authorization: Bearer <api-key>
 * - 请求体结构：model + input.messages + parameters
 * - 响应体结构：output.text / output.choices
 * - 流式协议：SSE data 格式不同
 */
@Component
public class DashScopeAdapter implements ModelAdapter {

    @Override
    public String supportedProtocol() {
        return "DASHSCOPE";
    }

    @Override
    public String getEndpoint(ModelConfig model) {
        // TODO: 拼接 DashScope API 端点
        return null;
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelConfig model) {
        // TODO: 设置 DashScope 认证头
        // TODO: 流式请求需要 X-DashScope-SSE: enable
    }

    @Override
    public Object convertRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: OpenAI 格式 → DashScope 格式
        // TODO: messages → input.messages, temperature → parameters.temperature
        return null;
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 同上，加入 stream 参数
        return null;
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        // TODO: DashScope 响应 → OpenAI 格式
        return null;
    }

    @Override
    public String convertStreamChunk(String chunk, ModelConfig model) {
        // TODO: DashScope SSE chunk → OpenAI SSE chunk
        return null;
    }
}
