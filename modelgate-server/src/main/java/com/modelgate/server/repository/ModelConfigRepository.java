package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 模型配置 R2DBC 响应式仓储
 */
public interface ModelConfigRepository extends ReactiveCrudRepository<ModelConfig, Long> {

    Mono<ModelConfig> findByModelName(String modelName);

    Flux<ModelConfig> findByModelType(String modelType);

    /** 查询所有活跃模型 */
    @Query("SELECT * FROM model_config WHERE status = 'ACTIVE'")
    Flux<ModelConfig> findAllActive();

    /** 批量按 ID 查询（路由引擎用） */
    Flux<ModelConfig> findAllByIdIn(Iterable<Long> ids);

    Flux<ModelConfig> findByProviderId(Long providerId);
}
