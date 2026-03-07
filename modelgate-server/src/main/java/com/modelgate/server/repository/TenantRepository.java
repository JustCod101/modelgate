package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.Tenant;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/**
 * 租户 R2DBC 响应式仓储
 */
public interface TenantRepository extends ReactiveCrudRepository<Tenant, Long> {

    Mono<Tenant> findByName(String name);

    // TODO: 按状态查询活跃租户列表
}
