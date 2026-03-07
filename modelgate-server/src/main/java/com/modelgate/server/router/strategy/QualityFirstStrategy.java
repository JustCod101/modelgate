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

import java.util.Comparator;

/**
 * 质量优先路由策略
 *
 * 从候选模型中选择优先级最高（priority 值最小）且健康的模型。
 * priority 相同时，选 weight 更大的（更稳定）。
 */
@Component
public class QualityFirstStrategy extends AbstractCandidateStrategy {

    public QualityFirstStrategy(ModelConfigRepository modelConfigRepo,
                                 ModelHealthService healthService,
                                 ObjectMapper objectMapper) {
        super(modelConfigRepo, healthService, objectMapper);
    }

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        return loadHealthyCandidatesOrError(rule)
                .collectSortedList(
                        Comparator.comparingInt((ModelConfig m) -> m.getPriority() != null ? m.getPriority() : Integer.MAX_VALUE)
                                .thenComparing((ModelConfig m) -> m.getWeight() != null ? m.getWeight() : 0, Comparator.reverseOrder())
                )
                .map(models -> new RoutingDecision(models.get(0), rule.getId(), supportedRuleType()));
    }

    @Override
    public String supportedRuleType() {
        return "QUALITY_FIRST";
    }
}
