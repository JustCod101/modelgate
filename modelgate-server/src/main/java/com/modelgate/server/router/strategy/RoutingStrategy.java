package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import reactor.core.publisher.Mono;

/**
 * 路由策略接口 — 策略模式，各种路由算法的统一抽象
 */
public interface RoutingStrategy {

    /**
     * 执行路由决策
     *
     * @param rule    匹配到的路由规则
     * @param request 路由请求上下文
     * @return 路由决策结果
     */
    Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request);

    /**
     * 该策略支持的规则类型
     */
    String supportedRuleType();
}
