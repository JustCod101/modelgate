package com.modelgate.server.domain.enums;

/**
 * 告警规则类型
 */
public enum AlertRuleType {
    /** 预算超额 */
    BUDGET_EXCEED,
    /** 错误率飙升 */
    ERROR_RATE,
    /** 延迟突增 */
    LATENCY_SPIKE,
    /** 模型宕机 */
    MODEL_DOWN,
    /** 配额耗尽 */
    QUOTA_EXHAUST
}
