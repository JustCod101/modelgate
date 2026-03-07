package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 路由规则实体 — 定义请求如何被分发到目标模型
 *
 * 规则类型：
 * - MODEL_ALIAS:    模型别名映射
 * - COST_OPTIMIZED: 成本优先，选最便宜的可用模型
 * - QUALITY_FIRST:  质量优先，选最高优先级模型
 * - AB_TEST:        A/B 灰度测试
 * - FALLBACK_CHAIN: 降级链路 主→备1→备2
 */
@Table("routing_rule")
public class RoutingRule {

    @Id
    private Long id;

    private String name;

    private String description;

    /** 规则类型 */
    private String ruleType;

    /** 匹配条件 JSON: {"tenant_ids":[1,2],"model_pattern":"gpt-*"} */
    private String matchCondition;

    /** 路由配置 JSON，结构随 ruleType 变化 */
    private String routeConfig;

    /** 规则优先级（数值越小优先级越高） */
    private Integer priority;

    private Boolean enabled;

    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }

    public String getMatchCondition() { return matchCondition; }
    public void setMatchCondition(String matchCondition) { this.matchCondition = matchCondition; }

    public String getRouteConfig() { return routeConfig; }
    public void setRouteConfig(String routeConfig) { this.routeConfig = routeConfig; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
