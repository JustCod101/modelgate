package com.modelgate.server.domain.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 路由规则实体 — 定义请求如何被分发到目标模型
 */
@Data
@Table("routing_rule")
public class RoutingRule {

    @Id
    private Long id;

    private String name;

    private String description;

    /** 规则类型：MODEL_ALIAS / COST_OPTIMIZED / QUALITY_FIRST / AB_TEST / FALLBACK_CHAIN */
    private String ruleType;

    /** 匹配条件 JSON: {"tenant_ids":[1,2],"model_pattern":"gpt-*"} */
    private String matchCondition;

    /** 路由配置 JSON，结构随 ruleType 变化 */
    private String routeConfig;

    /** 规则优先级（数值越小优先级越高） */
    private Integer priority;

    private Boolean enabled;

    private Instant createdAt;
}
