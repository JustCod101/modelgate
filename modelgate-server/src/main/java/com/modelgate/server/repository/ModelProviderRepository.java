package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.ModelProvider;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 模型提供商 R2DBC 响应式仓储
 */
public interface ModelProviderRepository extends ReactiveCrudRepository<ModelProvider, Long> {

    Mono<ModelProvider> findByName(String name);

    Flux<ModelProvider> findByStatus(String status);
}
