package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 延迟优先路由策略
 *
 * 选择历史平均延迟最低的健康模型：
 * 延迟数据来源于 Redis 中的滑动窗口统计
 */
@Component
public class LatencyFirstStrategy implements RoutingStrategy {

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        // TODO: 获取候选模型
        // TODO: 从 Redis 读取各模型的历史平均延迟
        // TODO: 过滤健康模型后按延迟排序，选最快的
        return Mono.empty();
    }

    @Override
    public String supportedRuleType() {
        return "LATENCY_FIRST";
    }
}
