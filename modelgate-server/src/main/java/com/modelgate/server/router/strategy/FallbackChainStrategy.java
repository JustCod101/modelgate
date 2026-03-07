package com.modelgate.server.router.strategy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.NoAvailableModelException;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import com.modelgate.server.service.ModelHealthService;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 降级链路路由策略
 *
 * 按 route_config.chain 定义的模型 ID 顺序依次尝试：
 * 1. 按链路顺序逐个检查模型是否 ACTIVE 且健康
 * 2. 返回第一个可用的模型
 * 3. 全部不可用时抛出 NoAvailableModelException
 *
 * 使用 concatMap 保证严格按顺序检查，不会并行打乱优先级
 */
@Component
public class FallbackChainStrategy extends AbstractCandidateStrategy {

    public FallbackChainStrategy(ModelConfigRepository modelConfigRepo,
                                  ModelHealthService healthService,
                                  ObjectMapper objectMapper) {
        super(modelConfigRepo, healthService, objectMapper);
    }

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        List<Long> chain = parseCandidateIds(rule);

        return Flux.fromIterable(chain)
                // 严格按链路顺序逐个检查
                .concatMap(modelId -> modelConfigRepo.findById(modelId)
                        .filter(m -> "ACTIVE".equals(m.getStatus()))
                        .filterWhen(m -> healthService.isHealthy(m.getId()))
                )
                // 取第一个可用的模型
                .next()
                .map(model -> {
                    RoutingDecision decision = new RoutingDecision(model, rule.getId(), supportedRuleType());
                    // 如果选中的不是链路中的第一个，标记为降级
                    decision.setFallback(!model.getId().equals(chain.get(0)));
                    return decision;
                })
                .switchIfEmpty(Mono.error(
                        new NoAvailableModelException("降级链路 [" + rule.getName() + "] 中所有模型均不可用")));
    }

    @Override
    public String supportedRuleType() {
        return "FALLBACK_CHAIN";
    }
}
