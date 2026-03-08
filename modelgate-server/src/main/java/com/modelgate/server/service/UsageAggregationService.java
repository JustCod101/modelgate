package com.modelgate.server.service;

import com.modelgate.server.domain.entity.Tenant;
import com.modelgate.server.domain.entity.UsageDaily;
import com.modelgate.server.domain.enums.AlertSeverity;
import com.modelgate.server.repository.RequestLogRepository;
import com.modelgate.server.repository.TenantRepository;
import com.modelgate.server.repository.UsageDailyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 用量汇总定时任务 — 将 request_log 明细聚合到 usage_daily 预聚合表
 *
 * 执行策略：
 * - 每日凌晨 02:00 执行前一天的汇总
 * - 按 (tenant_id, api_key_id, requested_model, date) 维度聚合
 * - 计算：request_count, success_count, error_count, total_tokens, cost_cents
 * - 计算：avg_latency_ms, p99_latency_ms
 * - 使用 UPSERT（INSERT ON CONFLICT UPDATE）避免重复
 *
 * 汇总后触发预算告警检查：
 * - 各租户月累计成本 vs monthly_budget_cents
 * - 达到 80% 发 WARNING，达到 100% 发 CRITICAL
 */
@Service
public class UsageAggregationService {

    private static final Logger log = LoggerFactory.getLogger(UsageAggregationService.class);

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private final RequestLogRepository requestLogRepository;
    private final UsageDailyRepository usageDailyRepository;
    private final TenantRepository tenantRepository;
    private final AlertService alertService;
    private final DatabaseClient databaseClient;

    public UsageAggregationService(RequestLogRepository requestLogRepository,
                                    UsageDailyRepository usageDailyRepository,
                                    TenantRepository tenantRepository,
                                    AlertService alertService,
                                    DatabaseClient databaseClient) {
        this.requestLogRepository = requestLogRepository;
        this.usageDailyRepository = usageDailyRepository;
        this.tenantRepository = tenantRepository;
        this.alertService = alertService;
        this.databaseClient = databaseClient;
    }

    /**
     * 每日凌晨 2 点执行前一天的汇总
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void dailyAggregation() {
        LocalDate yesterday = LocalDate.now(ZONE).minusDays(1);
        log.info("开始执行每日用量汇总 date={}", yesterday);

        aggregateDay(yesterday)
                .then(Mono.defer(() -> checkBudgetAlerts(yesterday)))
                .subscribe(
                        null,
                        e -> log.error("每日用量汇总失败 date={}: {}", yesterday, e.getMessage()),
                        () -> log.info("每日用量汇总完成 date={}", yesterday)
                );
    }

    /**
     * 聚合指定日期的请求日志到 usage_daily
     *
     * 使用原生 SQL UPSERT 一次性完成聚合写入，避免先查后写的并发问题
     */
    public Mono<Void> aggregateDay(LocalDate date) {
        ZonedDateTime dayStart = date.atStartOfDay(ZONE);
        ZonedDateTime dayEnd = date.plusDays(1).atStartOfDay(ZONE);
        Instant from = dayStart.toInstant();
        Instant to = dayEnd.toInstant();

        String upsertSql = """
                INSERT INTO usage_daily (tenant_id, api_key_id, model_name, date,
                    request_count, success_count, error_count,
                    prompt_tokens, completion_tokens, total_tokens, cost_cents,
                    avg_latency_ms, p99_latency_ms)
                SELECT
                    tenant_id, api_key_id, requested_model, :date,
                    COUNT(*)::int,
                    COUNT(*) FILTER (WHERE status_code = 200)::int,
                    COUNT(*) FILTER (WHERE status_code != 200)::int,
                    COALESCE(SUM(prompt_tokens), 0),
                    COALESCE(SUM(completion_tokens), 0),
                    COALESCE(SUM(total_tokens), 0),
                    COALESCE(SUM(cost_cents), 0),
                    COALESCE(AVG(total_latency_ms)::int, 0),
                    COALESCE(PERCENTILE_CONT(0.99) WITHIN GROUP (ORDER BY total_latency_ms)::int, 0)
                FROM request_log
                WHERE created_at >= :from AND created_at < :to
                GROUP BY tenant_id, api_key_id, requested_model
                ON CONFLICT (tenant_id, api_key_id, model_name, date)
                DO UPDATE SET
                    request_count = EXCLUDED.request_count,
                    success_count = EXCLUDED.success_count,
                    error_count = EXCLUDED.error_count,
                    prompt_tokens = EXCLUDED.prompt_tokens,
                    completion_tokens = EXCLUDED.completion_tokens,
                    total_tokens = EXCLUDED.total_tokens,
                    cost_cents = EXCLUDED.cost_cents,
                    avg_latency_ms = EXCLUDED.avg_latency_ms,
                    p99_latency_ms = EXCLUDED.p99_latency_ms
                """;

        return databaseClient.sql(upsertSql)
                .bind("date", date)
                .bind("from", from)
                .bind("to", to)
                .fetch()
                .rowsUpdated()
                .doOnNext(rows -> log.info("用量汇总写入 date={} rows={}", date, rows))
                .then();
    }

    /**
     * 检查各租户预算是否超额
     *
     * - 月累计成本 >= 100% budget → CRITICAL
     * - 月累计成本 >= 80% budget  → WARNING
     */
    private Mono<Void> checkBudgetAlerts(LocalDate date) {
        LocalDate monthStart = date.withDayOfMonth(1);
        LocalDate monthEnd = date;

        return tenantRepository.findByStatus("ACTIVE")
                .filter(tenant -> tenant.getMonthlyBudgetCents() != null && tenant.getMonthlyBudgetCents() > 0)
                .flatMap(tenant ->
                        usageDailyRepository.findByTenantIdAndDateBetween(
                                        tenant.getId(), monthStart, monthEnd)
                                .map(u -> u.getCostCents() != null ? u.getCostCents() : 0L)
                                .reduce(0L, Long::sum)
                                .flatMap(totalCost -> checkTenantBudget(tenant, totalCost))
                )
                .then();
    }

    private Mono<Void> checkTenantBudget(Tenant tenant, long totalCostCents) {
        long budget = tenant.getMonthlyBudgetCents();
        double usage = (double) totalCostCents / budget;

        if (usage >= 1.0) {
            String msg = String.format("租户 [%s] 月预算超额！已使用 %.1f%%（%d/%d 分）",
                    tenant.getName(), usage * 100, totalCostCents, budget);
            return alertService.sendAlert(AlertSeverity.CRITICAL, msg);
        } else if (usage >= 0.8) {
            String msg = String.format("租户 [%s] 月预算已使用 %.1f%%（%d/%d 分）",
                    tenant.getName(), usage * 100, totalCostCents, budget);
            return alertService.sendAlert(AlertSeverity.WARNING, msg);
        }

        return Mono.empty();
    }
}
