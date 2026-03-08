package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.RequestLog;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.time.Instant;

/**
 * 请求日志 R2DBC 响应式仓储（对应按月分区表）
 */
public interface RequestLogRepository extends ReactiveCrudRepository<RequestLog, Long> {

    /**
     * 用量聚合查询 — 按 (tenant_id, api_key_id, requested_model) 维度聚合指定时间范围的日志
     * 供 UsageAggregationService 定时任务使用
     *
     * 返回伪 RequestLog，用聚合字段填充：
     * - tenantId, apiKeyId, requestedModel: 分组维度
     * - promptTokens, completionTokens, totalTokens: SUM
     * - costCents: SUM
     * - totalLatencyMs: AVG (avgLatency)
     * - upstreamLatencyMs: P99 近似 (percentile_cont)
     * - statusCode: 总请求数 (requestCount)
     * - ttftMs: 成功数 (successCount)
     * - retryCount: 错误数 (errorCount)
     */
    @Query("SELECT NULL as id, NULL as request_id, tenant_id, api_key_id, " +
            "requested_model, NULL as actual_model_id, NULL as actual_provider, " +
            "SUM(prompt_tokens)::int as prompt_tokens, " +
            "SUM(completion_tokens)::int as completion_tokens, " +
            "SUM(total_tokens)::int as total_tokens, " +
            "SUM(cost_cents)::int as cost_cents, " +
            "AVG(total_latency_ms)::int as total_latency_ms, " +
            "PERCENTILE_CONT(0.99) WITHIN GROUP (ORDER BY total_latency_ms)::int as upstream_latency_ms, " +
            "COUNT(*)::int as status_code, " +
            "COUNT(*) FILTER (WHERE status_code = 200)::int as ttft_ms, " +
            "COUNT(*) FILTER (WHERE status_code != 200)::int as retry_count, " +
            "NULL as error_type, NULL as error_message, NULL as routing_rule_id, " +
            "NULL as is_fallback, NULL as is_cached, NULL as is_stream, NULL as created_at " +
            "FROM request_log " +
            "WHERE created_at >= :from AND created_at < :to " +
            "GROUP BY tenant_id, api_key_id, requested_model")
    Flux<RequestLog> aggregateByDimensions(Instant from, Instant to);
}
