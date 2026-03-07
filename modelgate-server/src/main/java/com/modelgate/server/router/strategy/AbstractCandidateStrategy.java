package com.modelgate.server.router.strategy;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.NoAvailableModelException;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.service.ModelHealthService;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 候选模型策略基类 — 提取各策略共用的候选模型加载与健康过滤逻辑
 */
public abstract class AbstractCandidateStrategy implements RoutingStrategy {

    protected final ModelConfigRepository modelConfigRepo;
    protected final ModelHealthService healthService;
    protected final ObjectMapper objectMapper;

    protected AbstractCandidateStrategy(ModelConfigRepository modelConfigRepo,
                                        ModelHealthService healthService,
                                        ObjectMapper objectMapper) {
        this.modelConfigRepo = modelConfigRepo;
        this.healthService = healthService;
        this.objectMapper = objectMapper;
    }

    /**
     * 从 route_config JSON 中解析候选模型 ID 列表
     *
     * 支持格式:
     * - {"candidates": [1, 2, 3]}
     * - {"chain": [1, 2, 3]}          (FallbackChain)
     * - {"variants": [{"model_id":1,"weight":70}, ...]}  (AB_TEST/WeightedRandom)
     */
    protected List<Long> parseCandidateIds(RoutingRule rule) {
        try {
            JsonNode root = objectMapper.readTree(rule.getRouteConfig());

            // candidates 格式
            if (root.has("candidates")) {
                return objectMapper.convertValue(root.get("candidates"),
                        new TypeReference<List<Long>>() {});
            }

            // chain 格式 (FallbackChain)
            if (root.has("chain")) {
                return objectMapper.convertValue(root.get("chain"),
                        new TypeReference<List<Long>>() {});
            }

            // variants 格式 (AB_TEST / WeightedRandom)
            if (root.has("variants")) {
                return root.get("variants").findValuesAsText("model_id").stream()
                        .map(Long::valueOf)
                        .toList();
            }

            throw new IllegalArgumentException("route_config 中未找到候选模型列表");
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("解析 route_config 失败: " + rule.getRouteConfig(), e);
        }
    }

    /**
     * 加载候选模型并过滤：仅保留 ACTIVE 且健康的模型
     */
    protected Flux<ModelConfig> loadHealthyCandidates(List<Long> candidateIds) {
        return modelConfigRepo.findAllByIdIn(candidateIds)
                .filter(m -> "ACTIVE".equals(m.getStatus()))
                .filterWhen(m -> healthService.isHealthy(m.getId()));
    }

    /**
     * 加载候选模型并过滤，无可用模型时抛异常
     */
    protected Flux<ModelConfig> loadHealthyCandidatesOrError(RoutingRule rule) {
        List<Long> ids = parseCandidateIds(rule);
        return loadHealthyCandidates(ids)
                .switchIfEmpty(Flux.error(
                        new NoAvailableModelException("规则 [" + rule.getName() + "] 无可用健康模型")));
    }
}
