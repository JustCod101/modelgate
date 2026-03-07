package com.modelgate.server.domain.vo;

/**
 * 用量统计 VO — 按租户/模型/日期维度的用量聚合
 */
public class UsageStatVO {

    private String modelName;
    private String date;

    private Integer requestCount;
    private Long totalTokens;
    private Long costCents;

    private Integer avgLatencyMs;
    private Integer p99LatencyMs;

    // TODO: getter/setter
}
