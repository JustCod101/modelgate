package com.modelgate.server.domain.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 告警规则实体
 */
@Data
@Table("alert_rule")
public class AlertRule {

    @Id
    private Long id;

    private String name;
    /** 告警规则类型：BUDGET_EXCEED / ERROR_RATE / LATENCY_SPIKE / MODEL_DOWN / QUOTA_EXHAUST */
    private String ruleType;
    /** 告警条件 JSON */
    private String condition;
    /** 通知配置 JSON */
    private String notification;
    private Boolean enabled;
    private Instant createdAt;
}
