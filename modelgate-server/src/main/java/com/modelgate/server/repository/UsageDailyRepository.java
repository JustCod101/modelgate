package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.UsageDaily;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

import java.time.LocalDate;

/**
 * 每日用量预聚合 R2DBC 响应式仓储
 */
public interface UsageDailyRepository extends ReactiveCrudRepository<UsageDaily, Long> {

    /** 查询租户在指定日期范围的用量 */
    Flux<UsageDaily> findByTenantIdAndDateBetween(Long tenantId, LocalDate from, LocalDate to);

    // TODO: 按模型维度查询用量
    // TODO: UPSERT 逻辑（定时聚合写入时用）
}
