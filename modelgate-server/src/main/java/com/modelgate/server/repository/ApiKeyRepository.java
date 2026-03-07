package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.ApiKey;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * API Key R2DBC 响应式仓储
 */
public interface ApiKeyRepository extends ReactiveCrudRepository<ApiKey, Long> {

    /** 通过 SHA-256 哈希查找（认证核心查询） */
    Mono<ApiKey> findByKeyHash(String keyHash);

    /** 查找租户下所有 Key */
    Flux<ApiKey> findByTenantId(Long tenantId);

    /** 异步更新最后使用时间 */
    @Modifying
    @Query("UPDATE api_key SET last_used_at = NOW() WHERE id = :id")
    Mono<Integer> updateLastUsed(Long id);
}
