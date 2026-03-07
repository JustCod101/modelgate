package com.modelgate.server.domain.enums;

/**
 * 路由规则类型
 */
public enum RoutingRuleType {
    /** 模型别名映射 */
    MODEL_ALIAS,
    /** 成本优先路由 */
    COST_OPTIMIZED,
    /** 质量优先路由 */
    QUALITY_FIRST,
    /** A/B 测试灰度 */
    AB_TEST,
    /** 降级链路 */
    FALLBACK_CHAIN
}
