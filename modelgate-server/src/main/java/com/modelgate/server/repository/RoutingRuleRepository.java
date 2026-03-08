package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.RoutingRule;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

/**
 * 路由规则 R2DBC 响应式仓储
 */
public interface RoutingRuleRepository extends ReactiveCrudRepository<RoutingRule, Long> {

    /** 按优先级排序查询所有启用的规则 */
    @Query("SELECT * FROM routing_rule WHERE enabled = true ORDER BY priority ASC")
    Flux<RoutingRule> findAllEnabledOrderByPriority();

    /** 按优先级排序查询全部规则 */
    Flux<RoutingRule> findAllByOrderByPriorityAsc();

    /** 按规则类型查询 */
    Flux<RoutingRule> findByRuleType(String ruleType);
}
