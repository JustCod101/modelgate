package com.modelgate.server.service;

import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 模型健康检查服务
 *
 * 健康状态存储在 Redis 中: health:{modelId} → "1"(健康) / "0"(不健康)
 * 供路由引擎在选择模型时实时过滤。
 */
@Service
public class ModelHealthService {

    private static final String HEALTH_KEY_PREFIX = "health:";

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    public ModelHealthService(ReactiveRedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 查询模型是否健康（路由引擎调用）
     *
     * @param modelId 模型配置 ID
     * @return true=健康, false=不健康, 无记录默认健康
     */
    public Mono<Boolean> isHealthy(Long modelId) {
        return redisTemplate.opsForValue()
                .get(HEALTH_KEY_PREFIX + modelId)
                .map("1"::equals)
                .defaultIfEmpty(true);
    }

    // TODO: 定时健康检查 healthCheck() — @Scheduled(fixedRate = 30000)
    // TODO: markHealthy(modelId, latencyMs)
    // TODO: markUnhealthy(modelId, errorMessage)
}
