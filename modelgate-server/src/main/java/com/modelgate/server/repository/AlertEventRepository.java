package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.AlertEvent;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * 告警事件 R2DBC 响应式仓储
 */
public interface AlertEventRepository extends ReactiveCrudRepository<AlertEvent, Long> {

    /** 查询未确认的告警 */
    Flux<AlertEvent> findByAcknowledgedFalseOrderByCreatedAtDesc();
}
