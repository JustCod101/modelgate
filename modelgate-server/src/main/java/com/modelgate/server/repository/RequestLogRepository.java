package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.RequestLog;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * 请求日志 R2DBC 响应式仓储（对应按月分区表）
 */
public interface RequestLogRepository extends ReactiveCrudRepository<RequestLog, Long> {

    // TODO: 按租户和时间范围查询日志
    // TODO: 按模型和时间范围查询日志
    // TODO: 用量聚合查询（供 UsageAggregationService 定时任务使用）
}
