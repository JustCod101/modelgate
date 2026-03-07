package com.modelgate.server.router.strategy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import com.modelgate.server.service.ModelHealthService;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 加权随机路由策略
 *
 * 按模型的 weight 字段分配流量比例：
 * 例如 A(weight=70) B(weight=30) → A 获得 70% 流量
 *
 * 算法：
 * 1. 计算所有健康候选模型的权重总和 totalWeight
 * 2. 生成 [0, totalWeight) 随机数
 * 3. 按累积权重遍历，落入哪段就选哪个模型
 */
@Component
public class WeightedRandomStrategy extends AbstractCandidateStrategy {

    public WeightedRandomStrategy(ModelConfigRepository modelConfigRepo,
                                    ModelHealthService healthService,
                                    ObjectMapper objectMapper) {
        super(modelConfigRepo, healthService, objectMapper);
    }

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        return loadHealthyCandidatesOrError(rule)
                .collectList()
                .map(models -> selectByWeight(models, rule));
    }

    private RoutingDecision selectByWeight(List<ModelConfig> models, RoutingRule rule) {
        int totalWeight = models.stream()
                .mapToInt(m -> m.getWeight() != null ? m.getWeight() : 1)
                .sum();

        int random = ThreadLocalRandom.current().nextInt(totalWeight);
        int cumulative = 0;

        for (ModelConfig m : models) {
            cumulative += (m.getWeight() != null ? m.getWeight() : 1);
            if (random < cumulative) {
                return new RoutingDecision(m, rule.getId(), supportedRuleType());
            }
        }

        // 理论上不会走到这里
        return new RoutingDecision(models.get(models.size() - 1), rule.getId(), supportedRuleType());
    }

    @Override
    public String supportedRuleType() {
        return "WEIGHTED_RANDOM";
    }
}
