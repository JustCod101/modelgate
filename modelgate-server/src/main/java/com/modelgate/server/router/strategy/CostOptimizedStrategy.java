package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 成本优先路由策略
 *
 * 从候选模型中选择价格最低且健康的模型：
 * 1. 解析 route_config 中的候选模型列表
 * 2. 过滤掉非活跃和不健康的模型
 * 3. 按 (input_price + output_price) 升序排列
 * 4. 选择最便宜的模型
 */
@Component
public class CostOptimizedStrategy implements RoutingStrategy {

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        // TODO: 解析候选模型 ID 列表
        // TODO: 查询并过滤活跃 + 健康模型
        // TODO: 按价格排序，选最便宜的
        return Mono.empty();
    }

    @Override
    public String supportedRuleType() {
        return "COST_OPTIMIZED";
    }
}
