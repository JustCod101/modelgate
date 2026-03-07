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
 * 成本优先路由策略
 *
 * 从候选模型中选择价格最低且健康的模型：
 * 1. 解析 route_config 中的候选模型 ID 列表
 * 2. 过滤掉非活跃和不健康的模型
 * 3. 按 (input_price + output_price) 升序排列
 * 4. 选择最便宜的模型
 */
@Component
public class CostOptimizedStrategy extends AbstractCandidateStrategy {

    public CostOptimizedStrategy(ModelConfigRepository modelConfigRepo,
                                  ModelHealthService healthService,
                                  ObjectMapper objectMapper) {
        super(modelConfigRepo, healthService, objectMapper);
    }

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        return loadHealthyCandidatesOrError(rule)
                .collectSortedList(Comparator.comparingInt(ModelConfig::getTotalPricePerMtok))
                .map(models -> new RoutingDecision(models.get(0), rule.getId(), supportedRuleType()));
    }

    @Override
    public String supportedRuleType() {
        return "COST_OPTIMIZED";
    }
}
