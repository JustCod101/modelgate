package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 请求日志实体 — 记录每次模型调用的详细信息（按月分区表）
 */
@Table("request_log")
public class RequestLog {

    @Id
    private Long id;

    /** 请求唯一标识 UUID */
    private String requestId;

    private Long tenantId;

    private Long apiKeyId;

    // ---- 请求信息 ----
    /** 用户请求的模型名 */
    private String requestedModel;
    /** 实际路由到的模型配置 ID */
    private Long actualModelId;
    /** 实际提供商名称 */
    private String actualProvider;

    // ---- Token 计量 ----
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;

    /** 成本（单位：分） */
    private Integer costCents;

    // ---- 性能指标 ----
    /** 首 Token 延迟（毫秒） */
    private Integer ttftMs;
    /** 端到端总延迟（毫秒） */
    private Integer totalLatencyMs;
    /** 上游模型延迟（毫秒） */
    private Integer upstreamLatencyMs;

    // ---- 状态 ----
    private Integer statusCode;
    private String errorType;
    private String errorMessage;

    // ---- 路由信息 ----
    private Long routingRuleId;
    private Integer retryCount;
    private Boolean isFallback;
    private Boolean isCached;

    /** 是否为流式请求 */
    private Boolean isStream;

    private Instant createdAt;

    // TODO: getter/setter 或引入 Lombok
    // TODO: Builder 模式便于在 MeteringService 中构建
}
