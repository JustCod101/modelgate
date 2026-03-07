package com.modelgate.server.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理面板数据控制器 — /admin/dashboard
 *
 * 接口列表：
 * - GET /admin/dashboard/overview   全局概览（今日请求数/Token/成本/活跃模型数）
 * - GET /admin/dashboard/costs      成本分析（按租户/模型/日期维度）
 * - GET /admin/dashboard/usage      用量趋势（时序数据）
 * - GET /admin/dashboard/top-tenants Top-N 租户用量排行
 * - GET /admin/health               各模型健康状态和熔断器状态
 * - GET /admin/alerts               告警事件列表
 * - PUT /admin/alerts/{id}/ack      确认告警
 */
@RestController
@RequestMapping("/admin/dashboard")
public class AdminDashboardController {

    // TODO: 注入 UsageDailyRepository, ModelHealthService, AlertService
    // TODO: 注入 ReactiveRedisTemplate（读取实时用量计数器）

    // TODO: GET /overview — 聚合今日实时数据（优先从 Redis 读取）
    // TODO: GET /costs — 从 usage_daily 按维度查询成本
    // TODO: GET /usage — 返回时序数据供前端图表渲染
    // TODO: GET /top-tenants — 按 Token 或成本排序的租户排行
}
