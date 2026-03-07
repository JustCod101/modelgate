package com.modelgate.server.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * 文本向量化响应 DTO — 兼容 OpenAI /v1/embeddings 返回格式
 */
@Data
public class EmbeddingResponse {

    private String object;
    private String model;
    private List<EmbeddingData> data;
    private ChatCompletionResponse.Usage usage;

    @Data
    public static class EmbeddingData {
        private String object;
        private Integer index;
        private List<Double> embedding;
    }
}
