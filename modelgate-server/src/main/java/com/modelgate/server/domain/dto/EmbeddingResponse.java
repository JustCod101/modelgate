package com.modelgate.server.domain.dto;

import java.util.List;

/**
 * 文本向量化响应 DTO — 兼容 OpenAI /v1/embeddings 返回格式
 */
public class EmbeddingResponse {

    private String object;
    private String model;

    private List<EmbeddingData> data;

    private ChatCompletionResponse.Usage usage;

    public static class EmbeddingData {
        private String object;
        private Integer index;
        private List<Double> embedding;

        // TODO: getter/setter
    }

    // TODO: getter/setter
}
