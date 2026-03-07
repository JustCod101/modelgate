package com.modelgate.server.domain.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 模型配置实体 — 定义模型的价格、性能、路由权重与熔断参数
 */
@Data
@Table("model_config")
public class ModelConfig {

    @Id
    private Long id;

    private Long providerId;

    /** 对外暴露的模型名（用户请求时使用） */
    private String modelName;

    /** 上游实际模型名（发给提供商的） */
    private String upstreamModel;

    /** 模型类型：CHAT / EMBEDDING / IMAGE / AUDIO */
    private String modelType;

    // ---- 成本配置（每百万 Token，单位：分） ----
    private Integer inputPricePerMtok;
    private Integer outputPricePerMtok;

    // ---- 性能配置 ----
    private Integer maxContextLength;
    private Integer maxOutputTokens;
    /** 默认超时（毫秒） */
    private Integer defaultTimeoutMs;
    /** 最大并发数 */
    private Integer maxConcurrent;

    // ---- 路由权重 ----
    /** 负载均衡权重 */
    private Integer weight;
    /** 路由优先级（0 为最高） */
    private Integer priority;
    /** 标签 JSON: ["fast","cheap","quality"] */
    private String tags;

    // ---- 熔断配置 ----
    private Boolean circuitBreakerEnabled;
    /** 失败率阈值（0.0 ~ 1.0） */
    private Double failureRateThreshold;
    /** 慢调用阈值（毫秒） */
    private Integer slowCallThresholdMs;

    private String status;

    private Instant createdAt;

    private Instant updatedAt;

    /** 计算总价格（输入 + 输出 每百万 Token 分） */
    public int getTotalPricePerMtok() {
        int input = inputPricePerMtok != null ? inputPricePerMtok : 0;
        int output = outputPricePerMtok != null ? outputPricePerMtok : 0;
        return input + output;
    }
}
