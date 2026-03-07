package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 告警规则实体
 *
 * 规则类型：BUDGET_EXCEED / ERROR_RATE / LATENCY_SPIKE / MODEL_DOWN / QUOTA_EXHAUST
 */
@Table("alert_rule")
public class AlertRule {

    @Id
    private Long id;

    private String name;

    /** 告警规则类型 */
    private String ruleType;

    /** 告警条件 JSON: {"threshold":80,"window_minutes":5} */
    private String condition;

    /** 通知配置 JSON: {"channels":["email","webhook"],"recipients":[...]} */
    private String notification;

    private Boolean enabled;

    private Instant createdAt;

    // TODO: getter/setter 或引入 Lombok
}
