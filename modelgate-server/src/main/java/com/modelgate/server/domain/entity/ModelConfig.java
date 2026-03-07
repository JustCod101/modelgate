package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 模型配置实体 — 定义模型的价格、性能、路由权重与熔断参数
 */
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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public String getUpstreamModel() { return upstreamModel; }
    public void setUpstreamModel(String upstreamModel) { this.upstreamModel = upstreamModel; }

    public String getModelType() { return modelType; }
    public void setModelType(String modelType) { this.modelType = modelType; }

    public Integer getInputPricePerMtok() { return inputPricePerMtok; }
    public void setInputPricePerMtok(Integer inputPricePerMtok) { this.inputPricePerMtok = inputPricePerMtok; }

    public Integer getOutputPricePerMtok() { return outputPricePerMtok; }
    public void setOutputPricePerMtok(Integer outputPricePerMtok) { this.outputPricePerMtok = outputPricePerMtok; }

    public Integer getMaxContextLength() { return maxContextLength; }
    public void setMaxContextLength(Integer maxContextLength) { this.maxContextLength = maxContextLength; }

    public Integer getMaxOutputTokens() { return maxOutputTokens; }
    public void setMaxOutputTokens(Integer maxOutputTokens) { this.maxOutputTokens = maxOutputTokens; }

    public Integer getDefaultTimeoutMs() { return defaultTimeoutMs; }
    public void setDefaultTimeoutMs(Integer defaultTimeoutMs) { this.defaultTimeoutMs = defaultTimeoutMs; }

    public Integer getMaxConcurrent() { return maxConcurrent; }
    public void setMaxConcurrent(Integer maxConcurrent) { this.maxConcurrent = maxConcurrent; }

    public Integer getWeight() { return weight; }
    public void setWeight(Integer weight) { this.weight = weight; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public Boolean getCircuitBreakerEnabled() { return circuitBreakerEnabled; }
    public void setCircuitBreakerEnabled(Boolean circuitBreakerEnabled) { this.circuitBreakerEnabled = circuitBreakerEnabled; }

    public Double getFailureRateThreshold() { return failureRateThreshold; }
    public void setFailureRateThreshold(Double failureRateThreshold) { this.failureRateThreshold = failureRateThreshold; }

    public Integer getSlowCallThresholdMs() { return slowCallThresholdMs; }
    public void setSlowCallThresholdMs(Integer slowCallThresholdMs) { this.slowCallThresholdMs = slowCallThresholdMs; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
