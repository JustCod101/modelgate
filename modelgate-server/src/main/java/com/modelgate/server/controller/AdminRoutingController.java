package com.modelgate.server.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.Result;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.RoutingRuleRepository;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 路由规则管理控制器 — /admin/routing-rules
 *
 * 接口列表：
 * - POST   /admin/routing-rules       创建路由规则
 * - GET    /admin/routing-rules       查询规则列表（按优先级排序）
 * - GET    /admin/routing-rules/{id}  查询规则详情
 * - PUT    /admin/routing-rules/{id}  更新规则配置
 * - DELETE /admin/routing-rules/{id}  删除规则
 * - PUT    /admin/routing-rules/{id}/toggle 启用/禁用规则
 */
@RestController
@RequestMapping("/admin/routing-rules")
public class AdminRoutingController {

    private final RoutingRuleRepository routingRuleRepository;
    private final ObjectMapper objectMapper;

    public AdminRoutingController(RoutingRuleRepository routingRuleRepository,
                                   ObjectMapper objectMapper) {
        this.routingRuleRepository = routingRuleRepository;
        this.objectMapper = objectMapper;
    }

    /** 创建路由规则 */
    @PostMapping
    public Mono<Result<RoutingRule>> create(@RequestBody RoutingRule rule) {
        // 校验 JSON 格式
        if (!isValidJson(rule.getMatchCondition())) {
            return Mono.just(Result.error(400, "matchCondition 不是合法 JSON"));
        }
        if (!isValidJson(rule.getRouteConfig())) {
            return Mono.just(Result.error(400, "routeConfig 不是合法 JSON"));
        }

        if (rule.getEnabled() == null) rule.setEnabled(true);
        rule.setCreatedAt(Instant.now());

        return routingRuleRepository.save(rule)
                .map(Result::ok);
    }

    /** 查询规则列表（按优先级排序） */
    @GetMapping
    public Mono<Result<List<RoutingRule>>> list() {
        return routingRuleRepository.findAllByOrderByPriorityAsc()
                .collectList()
                .map(Result::ok);
    }

    /** 查询规则详情 */
    @GetMapping("/{id}")
    public Mono<Result<RoutingRule>> getById(@PathVariable Long id) {
        return routingRuleRepository.findById(id)
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "路由规则不存在"));
    }

    /** 更新规则配置 */
    @PutMapping("/{id}")
    public Mono<Result<RoutingRule>> update(@PathVariable Long id,
                                             @RequestBody RoutingRule input) {
        return routingRuleRepository.findById(id)
                .flatMap(existing -> {
                    if (input.getName() != null) existing.setName(input.getName());
                    if (input.getDescription() != null) existing.setDescription(input.getDescription());
                    if (input.getRuleType() != null) existing.setRuleType(input.getRuleType());
                    if (input.getMatchCondition() != null) {
                        if (!isValidJson(input.getMatchCondition())) {
                            return Mono.just(Result.<RoutingRule>error(400, "matchCondition 不是合法 JSON"));
                        }
                        existing.setMatchCondition(input.getMatchCondition());
                    }
                    if (input.getRouteConfig() != null) {
                        if (!isValidJson(input.getRouteConfig())) {
                            return Mono.just(Result.<RoutingRule>error(400, "routeConfig 不是合法 JSON"));
                        }
                        existing.setRouteConfig(input.getRouteConfig());
                    }
                    if (input.getPriority() != null) existing.setPriority(input.getPriority());
                    if (input.getEnabled() != null) existing.setEnabled(input.getEnabled());

                    return routingRuleRepository.save(existing).map(Result::ok);
                })
                .defaultIfEmpty(Result.error(404, "路由规则不存在"));
    }

    /** 删除规则 */
    @DeleteMapping("/{id}")
    public Mono<Result<String>> delete(@PathVariable Long id) {
        return routingRuleRepository.findById(id)
                .flatMap(rule -> routingRuleRepository.delete(rule)
                        .thenReturn(Result.ok("路由规则已删除")))
                .defaultIfEmpty(Result.error(404, "路由规则不存在"));
    }

    /** 启用/禁用规则切换 */
    @PutMapping("/{id}/toggle")
    public Mono<Result<RoutingRule>> toggle(@PathVariable Long id) {
        return routingRuleRepository.findById(id)
                .flatMap(rule -> {
                    rule.setEnabled(!rule.getEnabled());
                    return routingRuleRepository.save(rule);
                })
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "路由规则不存在"));
    }

    /** 校验 JSON 格式 */
    private boolean isValidJson(String json) {
        if (json == null || json.isBlank()) return false;
        try {
            objectMapper.readTree(json);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
