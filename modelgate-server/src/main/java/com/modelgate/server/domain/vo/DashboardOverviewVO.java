package com.modelgate.server.domain.vo;

/**
 * 管理面板全局概览 VO
 */
public class DashboardOverviewVO {

    /** 今日总请求数 */
    private Long todayRequests;

    /** 今日总 Token 用量 */
    private Long todayTokens;

    /** 今日总成本（分） */
    private Long todayCostCents;

    /** 活跃租户数 */
    private Integer activeTenants;

    /** 活跃模型数 */
    private Integer activeModels;

    /** 当前熔断中的模型数 */
    private Integer openCircuitBreakers;

    // TODO: getter/setter
}
