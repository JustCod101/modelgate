package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 模型健康检查记录
 */
@Table("model_health")
public class ModelHealth {

    @Id
    private Long id;

    private Long modelConfigId;

    private Instant checkTime;

    private Boolean isHealthy;

    /** 检查延迟（毫秒） */
    private Integer latencyMs;

    private String errorMessage;

    /** 连续失败次数 */
    private Integer consecutiveFailures;

    // TODO: getter/setter 或引入 Lombok
}
