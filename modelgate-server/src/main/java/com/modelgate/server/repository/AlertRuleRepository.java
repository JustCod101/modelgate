package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.AlertRule;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * 告警规则 R2DBC 响应式仓储
 */
public interface AlertRuleRepository extends ReactiveCrudRepository<AlertRule, Long> {

    Flux<AlertRule> findByEnabledTrue();
}
