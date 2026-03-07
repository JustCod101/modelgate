package com.modelgate.server.service;

import org.springframework.stereotype.Service;

/**
 * 用量汇总定时任务 — 将 request_log 明细聚合到 usage_daily 预聚合表
 *
 * 执行策略：
 * - 每日凌晨 02:00 执行前一天的汇总
 * - 按 (tenant_id, api_key_id, model_name, date) 维度聚合
 * - 计算：request_count, success_count, error_count, total_tokens, cost_cents
 * - 计算：avg_latency_ms, p99_latency_ms
 * - 使用 UPSERT（INSERT ON CONFLICT UPDATE）避免重复
 *
 * 同时触发预算告警检查：
 * - 汇总后检查各租户月累计成本是否超过 monthly_budget_cents
 * - 达到 80% 发 WARNING，达到 100% 发 CRITICAL
 */
@Service
public class UsageAggregationService {

    // TODO: 注入 RequestLogRepository
    // TODO: 注入 UsageDailyRepository
    // TODO: 注入 TenantRepository
    // TODO: 注入 AlertService

    // TODO: @Scheduled(cron = "0 0 2 * * ?") 每日凌晨 2 点执行
    // TODO: aggregateYesterday() — 聚合前一天的请求日志
    // TODO: checkBudgetAlerts() — 检查各租户预算是否超额
}
