package com.modelgate.server.domain.dto;

import java.util.List;

/**
 * 文本向量化请求 DTO — 兼容 OpenAI /v1/embeddings 格式
 */
public class EmbeddingRequest {

    private String model;

    /** 待向量化的文本（支持单条或批量） */
    private Object input;

    /** 编码格式：float / base64 */
    private String encodingFormat;

    // TODO: getter/setter
}
