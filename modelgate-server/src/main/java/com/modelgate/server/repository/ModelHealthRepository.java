package com.modelgate.server.repository;

import com.modelgate.server.domain.entity.ModelHealth;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

/**
 * 模型健康记录 R2DBC 响应式仓储
 */
public interface ModelHealthRepository extends ReactiveCrudRepository<ModelHealth, Long> {

    /** 查询指定模型最新一条健康记录 */
    Mono<ModelHealth> findFirstByModelConfigIdOrderByCheckTimeDesc(Long modelConfigId);

    // TODO: 清理过期健康记录
}
