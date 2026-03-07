package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 加权随机路由策略
 *
 * 按模型的 weight 字段分配流量比例：
 * 例如 A(weight=70) B(weight=30) → A 获得 70% 流量
 */
@Component
public class WeightedRandomStrategy implements RoutingStrategy {

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        // TODO: 获取候选模型及其权重
        // TODO: 过滤健康模型
        // TODO: 按累积权重随机选取
        return Mono.empty();
    }

    @Override
    public String supportedRuleType() {
        return "WEIGHTED_RANDOM";
    }
}
