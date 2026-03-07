package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 模型提供商实体 — OpenAI / 通义千问 / 文心一言 / vLLM / Ollama
 */
@Table("model_provider")
public class ModelProvider {

    @Id
    private Long id;

    /** 标识名：openai, dashscope, qianfan, local-vllm, ollama */
    private String name;

    /** 显示名称 */
    private String displayName;

    /** 提供商 API 基础地址 */
    private String baseUrl;

    /** AES 加密存储的提供商 API Key */
    private String apiKeyEncrypted;

    /** 协议类型：OPENAI_COMPATIBLE / DASHSCOPE / QIANFAN / CUSTOM */
    private String protocolType;

    /** 健康检查端点 URL */
    private String healthCheckUrl;

    /** 状态：ACTIVE / INACTIVE */
    private String status;

    /** 额外配置 JSON */
    private String config;

    private Instant createdAt;

    private Instant updatedAt;

    // TODO: getter/setter 或引入 Lombok
}
