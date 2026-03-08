package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.UsageDaily;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.time.LocalDate;

/**
 * 每日用量预聚合 R2DBC 响应式仓储
 */
public interface UsageDailyRepository extends ReactiveCrudRepository<UsageDaily, Long> {

    /** 查询租户在指定日期范围的用量 */
    Flux<UsageDaily> findByTenantIdAndDateBetween(Long tenantId, LocalDate from, LocalDate to);

    /** 按模型和日期范围查询用量 */
    Flux<UsageDaily> findByModelNameAndDateBetween(String modelName, LocalDate from, LocalDate to);

    /** 查询日期范围内所有用量数据 */
    Flux<UsageDaily> findByDateBetween(LocalDate from, LocalDate to);

    /** 按日期汇总全局用量（趋势图） */
    @Query("SELECT NULL as id, NULL as tenant_id, NULL as api_key_id, NULL as model_name, " +
            "date, SUM(request_count)::int as request_count, SUM(success_count)::int as success_count, " +
            "SUM(error_count)::int as error_count, SUM(prompt_tokens) as prompt_tokens, " +
            "SUM(completion_tokens) as completion_tokens, SUM(total_tokens) as total_tokens, " +
            "SUM(cost_cents) as cost_cents, AVG(avg_latency_ms)::int as avg_latency_ms, " +
            "MAX(p99_latency_ms) as p99_latency_ms " +
            "FROM usage_daily WHERE date BETWEEN :from AND :to " +
            "GROUP BY date ORDER BY date")
    Flux<UsageDaily> aggregateByDate(LocalDate from, LocalDate to);

    /** 按模型汇总用量（成本分析） */
    @Query("SELECT NULL as id, NULL as tenant_id, NULL as api_key_id, model_name, " +
            "NULL as date, SUM(request_count)::int as request_count, SUM(success_count)::int as success_count, " +
            "SUM(error_count)::int as error_count, SUM(prompt_tokens) as prompt_tokens, " +
            "SUM(completion_tokens) as completion_tokens, SUM(total_tokens) as total_tokens, " +
            "SUM(cost_cents) as cost_cents, AVG(avg_latency_ms)::int as avg_latency_ms, " +
            "MAX(p99_latency_ms) as p99_latency_ms " +
            "FROM usage_daily WHERE date BETWEEN :from AND :to " +
            "GROUP BY model_name ORDER BY cost_cents DESC")
    Flux<UsageDaily> aggregateByModel(LocalDate from, LocalDate to);

    /** 按租户汇总用量（Top-N 排行） */
    @Query("SELECT NULL as id, tenant_id, NULL as api_key_id, NULL as model_name, " +
            "NULL as date, SUM(request_count)::int as request_count, SUM(success_count)::int as success_count, " +
            "SUM(error_count)::int as error_count, SUM(prompt_tokens) as prompt_tokens, " +
            "SUM(completion_tokens) as completion_tokens, SUM(total_tokens) as total_tokens, " +
            "SUM(cost_cents) as cost_cents, AVG(avg_latency_ms)::int as avg_latency_ms, " +
            "MAX(p99_latency_ms) as p99_latency_ms " +
            "FROM usage_daily WHERE date BETWEEN :from AND :to " +
            "GROUP BY tenant_id ORDER BY cost_cents DESC")
    Flux<UsageDaily> aggregateByTenant(LocalDate from, LocalDate to);
}
