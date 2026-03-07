package com.modelgate.server.domain.vo;

/**
 * 模型健康状态 VO
 */
public class ModelHealthVO {

    private Long modelId;
    private String modelName;
    private String providerName;
    private Boolean healthy;
    /** 最近一次检查延迟（毫秒） */
    private Integer latencyMs;
    /** 熔断器状态：CLOSED / OPEN / HALF_OPEN */
    private String circuitBreakerState;
    /** 连续失败次数 */
    private Integer consecutiveFailures;

    // TODO: getter/setter
}
