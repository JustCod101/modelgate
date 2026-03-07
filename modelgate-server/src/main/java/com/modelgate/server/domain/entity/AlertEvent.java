package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 告警事件记录
 */
@Table("alert_event")
public class AlertEvent {

    @Id
    private Long id;

    private Long ruleId;

    /** 告警级别：INFO / WARNING / CRITICAL */
    private String severity;

    private String message;

    /** 上下文信息 JSON */
    private String context;

    /** 是否已确认 */
    private Boolean acknowledged;

    private Instant createdAt;

    // TODO: getter/setter 或引入 Lombok
}
