package com.modelgate.server.router.strategy;

import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.router.RoutingDecision;
import com.modelgate.server.router.RoutingRequest;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * 降级链路路由策略
 *
 * 按配置的模型链顺序尝试，前一个不可用自动切下一个：
 * 例如 chain: [GPT-4o, GPT-4o-mini, 通义千问] → 依次尝试
 */
@Component
public class FallbackChainStrategy implements RoutingStrategy {

    @Override
    public Mono<RoutingDecision> execute(RoutingRule rule, RoutingRequest request) {
        // TODO: 解析 route_config 中的 chain 列表
        // TODO: 用 Flux.concatMap 依次检查模型健康状态
        // TODO: 返回第一个健康的模型
        // TODO: 全部不可用时抛出 NoAvailableModelException
        return Mono.empty();
    }

    @Override
    public String supportedRuleType() {
        return "FALLBACK_CHAIN";
    }
}
