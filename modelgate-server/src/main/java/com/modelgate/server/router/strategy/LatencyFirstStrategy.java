package com.modelgate.server.router.strategy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import com.modelgate.server.service.ModelHealthService;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;

/**
 * 延迟优先路由策略
 *
 * 选择历史平均延迟最低的健康模型：
 * 1. 加载候选健康模型
 * 2. 从 Redis 读取各模型的近期平均延迟 (latency:avg:{modelId})
 * 3. 按延迟升序排列，选最快的
 * 4. 无延迟数据时退化为按 priority 排序
 */
@Component
public class LatencyFirstStrategy extends AbstractCandidateStrategy {

    /** Redis 中存储模型平均延迟的 Key 前缀 */
    private static final String LATENCY_KEY_PREFIX = "latency:avg:";

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    public LatencyFirstStrategy(ModelConfigRepository modelConfigRepo,
                                 ModelHealthService healthService,
                                 ObjectMapper objectMapper,
                                 ReactiveRedisTemplate<String, String> redisTemplate) {
        super(modelConfigRepo, healthService, objectMapper);
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        return loadHealthyCandidatesOrError(rule)
                .collectList()
                .flatMap(models -> attachLatencyAndSelect(models, rule));
    }

    /**
     * 为每个候选模型附加延迟数据，排序后选出最快的
     */
    private Mono<RoutingDecision> attachLatencyAndSelect(List<ModelConfig> models, RoutingRule rule) {
        // 并行查询所有候选模型的平均延迟
        return reactor.core.publisher.Flux.fromIterable(models)
                .flatMap(model -> redisTemplate.opsForValue()
                        .get(LATENCY_KEY_PREFIX + model.getId())
                        .map(val -> new ModelLatency(model, parseLong(val)))
                        .defaultIfEmpty(new ModelLatency(model, Long.MAX_VALUE))
                )
                .collectSortedList(Comparator.comparingLong(ModelLatency::latency))
                .map(sorted -> new RoutingDecision(sorted.get(0).model(), rule.getId(), supportedRuleType()));
    }

    private long parseLong(String val) {
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    private record ModelLatency(ModelConfig model, long latency) {}

    @Override
    public String supportedRuleType() {
        return "LATENCY_FIRST";
    }
}
