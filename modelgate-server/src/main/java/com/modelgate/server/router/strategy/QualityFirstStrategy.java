package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 质量优先路由策略
 *
 * 从候选模型中选择优先级最高（priority 值最小）且健康的模型
 */
@Component
public class QualityFirstStrategy implements RoutingStrategy {

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        // TODO: 解析候选模型
        // TODO: 过滤活跃 + 健康模型
        // TODO: 按 priority 升序排列，选最高优先级
        return Mono.empty();
    }

    @Override
    public String supportedRuleType() {
        return "QUALITY_FIRST";
    }
}
