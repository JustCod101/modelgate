package com.modelgate.server.router;

import com.modelgate.server.domain.entity.ModelConfig;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 路由决策结果 — 由 SmartRouter 产出，传递给 ProxyFilter 使用
 */
@Data
@NoArgsConstructor
public class RoutingDecision {

    public static final String ATTRIBUTE_KEY = "X-Routing-Decision";

    /** 选中的目标模型配置 */
    private ModelConfig model;
    /** 命中的路由规则 ID */
    private Long ruleId;
    /** 路由策略名称（用于日志和监控） */
    private String strategy;
    /** 租户 ID（从 TenantContext 传递） */
    private Long tenantId;
    /** API Key ID */
    private Long apiKeyId;
    /** 是否为降级路由 */
    private boolean fallback;

    public RoutingDecision(ModelConfig model, Long ruleId, String strategy) {
        this.model = model;
        this.ruleId = ruleId;
        this.strategy = strategy;
    }
}
