package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDate;

/**
 * 每日用量预聚合实体 — 定时任务从 request_log 汇总写入，避免实时 COUNT
 */
@Table("usage_daily")
public class UsageDaily {

    @Id
    private Long id;

    private Long tenantId;

    private Long apiKeyId;

    private String modelName;

    /** 统计日期 */
    private LocalDate date;

    private Integer requestCount;
    private Integer successCount;
    private Integer errorCount;

    private Long promptTokens;
    private Long completionTokens;
    private Long totalTokens;

    /** 累计成本（分） */
    private Long costCents;

    /** 平均延迟（毫秒） */
    private Integer avgLatencyMs;

    /** P99 延迟（毫秒） */
    private Integer p99LatencyMs;

    // TODO: getter/setter 或引入 Lombok
}
