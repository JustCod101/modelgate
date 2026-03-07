package com.modelgate.server.router;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.NoAvailableModelException;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.RoutingRuleRepository;
import com.modelgate.server.router.strategy.RoutingStrategy;
import com.modelgate.server.service.ModelHealthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 智能路由引擎 — 核心路由决策入口
 *
 * 路由流程：
 * 1. 加载所有启用的路由规则（按 priority ASC 排序）
 * 2. 按顺序匹配 match_condition（tenant_id / model_pattern / tags）
 * 3. 命中第一个匹配规则后，委派给对应 Strategy 执行
 * 4. 无匹配规则时走默认直接路由（按 model_name 精确匹配活跃且健康的模型）
 */
@Service
public class SmartRouter {

    private static final Logger log = LoggerFactory.getLogger(SmartRouter.class);

    private final RoutingRuleRepository routingRuleRepo;
    private final ModelConfigRepository modelConfigRepo;
    private final ModelHealthService healthService;
    private final ObjectMapper objectMapper;

    /** 策略注册表: ruleType → Strategy 实例 */
    private final Map<String, RoutingStrategy> strategyMap;

    public SmartRouter(RoutingRuleRepository routingRuleRepo,
                       ModelConfigRepository modelConfigRepo,
                       ModelHealthService healthService,
                       ObjectMapper objectMapper,
                       List<RoutingStrategy> strategies) {
        this.routingRuleRepo = routingRuleRepo;
        this.modelConfigRepo = modelConfigRepo;
        this.healthService = healthService;
        this.objectMapper = objectMapper;
        this.strategyMap = strategies.stream()
                .collect(Collectors.toMap(RoutingStrategy::supportedRuleType, Function.identity()));
    }

    /**
     * 执行路由决策
     *
     * @param request 路由请求上下文（模型名、租户ID、标签等）
     * @return 路由决策结果
     */
    public Mono<RoutingDecision> route(RoutingRequest request) {
        return findFirstMatchingRule(request)
                .flatMap(rule -> executeStrategy(rule, request))
                .switchIfEmpty(defaultRoute(request))
                .doOnNext(decision -> {
                    decision.setTenantId(request.getTenantId());
                    decision.setApiKeyId(request.getApiKeyId());
                    log.debug("路由决策: model={}, strategy={}, ruleId={}, tenant={}",
                            decision.getModel().getModelName(),
                            decision.getStrategy(),
                            decision.getRuleId(),
                            decision.getTenantId());
                });
    }

    /**
     * 按优先级遍历所有启用规则，返回第一个匹配的规则
     */
    private Mono<RoutingRule> findFirstMatchingRule(RoutingRequest request) {
        return routingRuleRepo.findAllEnabledOrderByPriority()
                .filter(rule -> matchesCondition(rule, request))
                .next();
    }

    /**
     * 匹配路由规则的 match_condition
     *
     * match_condition JSON 结构:
     * {
     *   "tenant_ids": [1, 2, 3],         — 限定租户（可选）
     *   "model_pattern": "gpt-*",         — 模型名通配符匹配（可选）
     *   "tags": ["internal", "premium"]   — 标签匹配（可选，任一命中即可）
     * }
     *
     * 所有存在的条件必须全部满足（AND 逻辑），缺失的条件视为不限制
     */
    private boolean matchesCondition(RoutingRule rule, RoutingRequest request) {
        if (rule.getMatchCondition() == null || rule.getMatchCondition().isBlank()) {
            return true;
        }

        try {
            JsonNode condition = objectMapper.readTree(rule.getMatchCondition());

            // 租户 ID 匹配
            if (condition.has("tenant_ids")) {
                List<Long> tenantIds = objectMapper.convertValue(
                        condition.get("tenant_ids"), new TypeReference<List<Long>>() {});
                if (request.getTenantId() == null || !tenantIds.contains(request.getTenantId())) {
                    return false;
                }
            }

            // 模型名通配符匹配
            if (condition.has("model_pattern")) {
                String pattern = condition.get("model_pattern").asText();
                if (!matchModelPattern(request.getRequestedModel(), pattern)) {
                    return false;
                }
            }

            // 标签匹配（请求标签与规则标签有交集即可）
            if (condition.has("tags")) {
                List<String> ruleTags = objectMapper.convertValue(
                        condition.get("tags"), new TypeReference<List<String>>() {});
                List<String> requestTags = request.getTags();
                if (requestTags == null || requestTags.stream().noneMatch(ruleTags::contains)) {
                    return false;
                }
            }

            return true;
        } catch (Exception e) {
            log.warn("解析 match_condition 失败: ruleId={}, condition={}",
                    rule.getId(), rule.getMatchCondition(), e);
            return false;
        }
    }

    /**
     * 模型名通配符匹配
     * 支持: "gpt-*" 匹配 "gpt-4o", "gpt-4o-mini"
     *       "*" 匹配所有
     *       "gpt-4o" 精确匹配
     */
    private boolean matchModelPattern(String modelName, String pattern) {
        if (modelName == null) {
            return false;
        }
        if ("*".equals(pattern)) {
            return true;
        }
        if (pattern.endsWith("*")) {
            String prefix = pattern.substring(0, pattern.length() - 1);
            return modelName.startsWith(prefix);
        }
        if (pattern.startsWith("*")) {
            String suffix = pattern.substring(1);
            return modelName.endsWith(suffix);
        }
        return modelName.equals(pattern);
    }

    /**
     * 根据规则类型委派到对应的路由策略
     */
    private Mono<RoutingDecision> executeStrategy(RoutingRule rule, RoutingRequest request) {
        RoutingStrategy strategy = strategyMap.get(rule.getRuleType());
        if (strategy == null) {
            log.warn("未知的路由规则类型: {}, ruleId={}", rule.getRuleType(), rule.getId());
            return Mono.empty();
        }
        return strategy.execute(rule, request);
    }

    /**
     * 默认路由 — 无匹配规则时按 model_name 精确匹配
     *
     * 查找与请求模型名一致且活跃、健康的第一个模型
     */
    private Mono<RoutingDecision> defaultRoute(RoutingRequest request) {
        return modelConfigRepo.findByModelName(request.getRequestedModel())
                .filter(m -> "ACTIVE".equals(m.getStatus()))
                .filterWhen(m -> healthService.isHealthy(m.getId()))
                .map(model -> new RoutingDecision(model, null, "DEFAULT"))
                .switchIfEmpty(Mono.error(
                        new NoAvailableModelException(
                                "模型不可用: " + request.getRequestedModel())));
    }
}
