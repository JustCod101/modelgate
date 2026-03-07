package com.modelgate.server.router;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 智能路由引擎 — 核心路由决策入口
 *
 * 路由流程：
 * 1. 加载所有启用的路由规则，按优先级排序
 * 2. 遍历规则，匹配第一个满足条件的规则
 * 3. 根据规则类型委派给对应的路由策略执行
 * 4. 无匹配规则时走默认直接路由（按 model_name 精确匹配）
 */
@Service
public class SmartRouter {

    // TODO: 注入 RoutingRuleRepository, ModelConfigRepository, ModelHealthService

    /**
     * 执行路由决策
     */
    public Mono<RoutingDecision> route(RoutingRequest request) {
        // TODO: 加载并匹配路由规则
        // TODO: 根据 rule_type 委派到对应 Strategy
        // TODO: 无匹配规则时走 defaultRoute
        return Mono.empty();
    }

    // TODO: findMatchingRules() — 加载规则并匹配条件
    // TODO: defaultRoute() — 默认按 model_name 直接路由
}
