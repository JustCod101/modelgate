package com.modelgate.server.adapter;

import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * 文心一言（百度千帆）适配器
 *
 * 千帆 API 与 OpenAI 格式的主要差异：
 * - 认证方式：access_token 参数（OAuth2 获取）
 * - 端点路径：按模型名区分 URL
 * - 请求体：messages 字段兼容，但参数名略有差异
 * - 响应体：result 字段 vs choices
 */
@Component
public class QianFanAdapter implements ModelAdapter {

    @Override
    public String supportedProtocol() {
        return "QIANFAN";
    }

    @Override
    public String getChatEndpoint(ModelProvider provider, ModelConfig model) {
        // TODO: 拼接千帆 API 端点（含 access_token）
        return null;
    }

    @Override
    public void setHeaders(HttpHeaders headers, ModelProvider provider, ModelConfig model) {
        // TODO: 设置千帆请求头
    }

    @Override
    public Object convertRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: OpenAI 格式 → 千帆格式
        return null;
    }

    @Override
    public Object convertStreamRequest(ChatCompletionRequest request, ModelConfig model) {
        // TODO: 同上，加入 stream=true
        return null;
    }

    @Override
    public ChatCompletionResponse parseResponse(String responseBody) {
        // TODO: 千帆响应 → OpenAI 格式
        return null;
    }

    @Override
    public String convertStreamChunk(String chunk, ModelConfig model) {
        // TODO: 千帆 SSE chunk → OpenAI SSE chunk
        return null;
    }
}
