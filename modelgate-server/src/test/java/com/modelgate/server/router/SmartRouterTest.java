package com.modelgate.server.router;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.common.NoAvailableModelException;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RoutingRule;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.RoutingRuleRepository;
import com.modelgate.server.router.strategy.RoutingStrategy;
import com.modelgate.server.service.ModelHealthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SmartRouterTest {

    private SmartRouter smartRouter;
    private RoutingRuleRepository routingRuleRepo;
    private ModelConfigRepository modelConfigRepo;
    private ModelHealthService healthService;
    private ObjectMapper objectMapper;

    // 模拟一个测试策略
    private RoutingStrategy mockStrategy;

    @BeforeEach
    void setUp() {
        routingRuleRepo = mock(RoutingRuleRepository.class);
        modelConfigRepo = mock(ModelConfigRepository.class);
        healthService = mock(ModelHealthService.class);
        objectMapper = new ObjectMapper();

        mockStrategy = mock(RoutingStrategy.class);
        when(mockStrategy.supportedRuleType()).thenReturn("TEST_STRATEgy");

        smartRouter = new SmartRouter(
                routingRuleRepo,
                modelConfigRepo,
                healthService,
                objectMapper,
                List.of(mockStrategy)
        );
    }

    @Test
    void route_NoMatchingRule_ShouldUseDefaultRoute() {
        RoutingRequest request = new RoutingRequest();
        request.setRequestedModel("gpt-3.5-turbo");
        request.setTenantId(1L);
        request.setApiKeyId(10L);

        // Mock 没有任何启用的路由规则
        when(routingRuleRepo.findAllEnabledOrderByPriority()).thenReturn(Flux.empty());

        // Mock 默认路由查询模型
        ModelConfig activeModel = new ModelConfig();
        activeModel.setId(100L);
        activeModel.setModelName("gpt-3.5-turbo");
        activeModel.setStatus("ACTIVE");

        when(modelConfigRepo.findByModelName("gpt-3.5-turbo")).thenReturn(Mono.just(activeModel));
        when(healthService.isHealthy(100L)).thenReturn(Mono.just(true));

        StepVerifier.create(smartRouter.route(request))
                .assertNext(decision -> {
                    assertEquals(100L, decision.getModel().getId());
                    assertEquals("DEFAULT", decision.getStrategy());
                    assertEquals(1L, decision.getTenantId());
                    assertEquals(10L, decision.getApiKeyId());
                })
                .verifyComplete();

        verify(modelConfigRepo).findByModelName("gpt-3.5-turbo");
    }

    @Test
    void route_NoMatchingRuleAndNoDefaultModel_ShouldThrowException() {
        RoutingRequest request = new RoutingRequest();
        request.setRequestedModel("gpt-4-unknown");

        when(routingRuleRepo.findAllEnabledOrderByPriority()).thenReturn(Flux.empty());
        when(modelConfigRepo.findByModelName("gpt-4-unknown")).thenReturn(Mono.empty());

        StepVerifier.create(smartRouter.route(request))
                .expectErrorMatches(throwable ->
                        throwable instanceof NoAvailableModelException &&
                        throwable.getMessage().contains("模型不可用: gpt-4-unknown")
                )
                .verify();
    }

    @Test
    void route_RuleMatches_TenantIdAndModelPattern() {
        RoutingRequest request = new RoutingRequest();
        request.setRequestedModel("gpt-4o-mini");
        request.setTenantId(1L);

        RoutingRule matchingRule = new RoutingRule();
        matchingRule.setId(10L);
        matchingRule.setRuleType("TEST_STRATEgy");
        matchingRule.setMatchCondition("{\"tenant_ids\":[1,2], \"model_pattern\":\"gpt-4o*\"}");

        // 第一个规则不匹配（租户 ID 不同）
        RoutingRule unmatchingRule = new RoutingRule();
        unmatchingRule.setId(11L);
        unmatchingRule.setMatchCondition("{\"tenant_ids\":[3]}");

        when(routingRuleRepo.findAllEnabledOrderByPriority())
                .thenReturn(Flux.just(unmatchingRule, matchingRule));

        // 模拟策略执行结果
        ModelConfig mockTargetModel = new ModelConfig();
        mockTargetModel.setModelName("target-model-1");
        RoutingDecision strategyDecision = new RoutingDecision(mockTargetModel, 10L, "TEST_STRATEgy");
        when(mockStrategy.execute(eq(matchingRule), any(RoutingRequest.class)))
                .thenReturn(Mono.just(strategyDecision));

        StepVerifier.create(smartRouter.route(request))
                .assertNext(decision -> {
                    assertEquals("target-model-1", decision.getModel().getModelName());
                    assertEquals(10L, decision.getRuleId());
                    assertEquals("TEST_STRATEgy", decision.getStrategy());
                    assertEquals(1L, decision.getTenantId());
                })
                .verifyComplete();

        verify(mockStrategy).execute(eq(matchingRule), eq(request));
        // 不应该触发默认路由
        verifyNoInteractions(modelConfigRepo);
    }

    @Test
    void route_RuleMatches_Tags() {
        RoutingRequest request = new RoutingRequest();
        request.setRequestedModel("claude-3-haiku");
        request.setTags(List.of("fast", "internal"));

        RoutingRule tagRule = new RoutingRule();
        tagRule.setId(20L);
        tagRule.setRuleType("TEST_STRATEgy");
        tagRule.setMatchCondition("{\"tags\":[\"fast\", \"cheap\"]}");

        when(routingRuleRepo.findAllEnabledOrderByPriority()).thenReturn(Flux.just(tagRule));

        ModelConfig mockTargetModel = new ModelConfig();
        mockTargetModel.setModelName("claude-haiku-target");
        RoutingDecision strategyDecision = new RoutingDecision(mockTargetModel, 20L, "TEST_STRATEgy");
        when(mockStrategy.execute(eq(tagRule), any(RoutingRequest.class)))
                .thenReturn(Mono.just(strategyDecision));

        StepVerifier.create(smartRouter.route(request))
                .assertNext(decision -> {
                    assertEquals("claude-haiku-target", decision.getModel().getModelName());
                    assertEquals(20L, decision.getRuleId());
                })
                .verifyComplete();
    }

    @Test
    void route_UnknownStrategyType_ShouldReturnEmptyAndFallbackToDefault() {
        RoutingRequest request = new RoutingRequest();
        request.setRequestedModel("gpt-3.5-turbo");

        RoutingRule unknownStrategyRule = new RoutingRule();
        unknownStrategyRule.setId(30L);
        unknownStrategyRule.setRuleType("UNKNOWN_STRATEGY"); // 这是一个未注册的策略
        unknownStrategyRule.setMatchCondition("{}"); // 匹配所有

        when(routingRuleRepo.findAllEnabledOrderByPriority()).thenReturn(Flux.just(unknownStrategyRule));

        // Mock 默认路由
        ModelConfig activeModel = new ModelConfig();
        activeModel.setId(100L);
        activeModel.setModelName("gpt-3.5-turbo");
        activeModel.setStatus("ACTIVE");
        
        when(modelConfigRepo.findByModelName("gpt-3.5-turbo")).thenReturn(Mono.just(activeModel));
        when(healthService.isHealthy(100L)).thenReturn(Mono.just(true));

        StepVerifier.create(smartRouter.route(request))
                .assertNext(decision -> {
                    // 尽管匹配到了规则，但策略执行返回空，最终回退到默认路由
                    assertEquals("DEFAULT", decision.getStrategy());
                    assertEquals(100L, decision.getModel().getId());
                })
                .verifyComplete();
    }
}
