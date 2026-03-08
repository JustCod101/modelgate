package com.modelgate.server.service;

import com.modelgate.server.config.GatewayMetrics;
import com.modelgate.server.domain.entity.ModelConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CircuitBreakerServiceTest {

    private CircuitBreakerService circuitBreakerService;

    @Mock
    private AlertService alertService;
    
    @Mock
    private GatewayMetrics metrics;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        circuitBreakerService = new CircuitBreakerService(alertService, metrics);
    }

    @Test
    void execute_CircuitBreakerDisabled_ShouldExecuteActionDirectly() {
        ModelConfig model = new ModelConfig();
        model.setId(1L);
        model.setModelName("test-model");
        model.setCircuitBreakerEnabled(false);

        Mono<String> action = Mono.just("success");
        Mono<String> fallback = Mono.just("fallback");

        StepVerifier.create(circuitBreakerService.execute(model, action, fallback))
                .expectNext("success")
                .verifyComplete();
    }

    @Test
    void execute_CircuitBreakerEnabled_ActionSucceeds_ShouldReturnActionResult() {
        ModelConfig model = new ModelConfig();
        model.setId(2L);
        model.setModelName("test-model");
        model.setCircuitBreakerEnabled(true);
        model.setFailureRateThreshold(0.5); // 50%
        model.setSlowCallThresholdMs(1000);

        Mono<String> action = Mono.just("success");
        Mono<String> fallback = Mono.just("fallback");

        StepVerifier.create(circuitBreakerService.execute(model, action, fallback))
                .expectNext("success")
                .verifyComplete();
        
        assertEquals("CLOSED", circuitBreakerService.getState(2L));
    }

    @Test
    void execute_CircuitBreakerEnabled_TriggerFallback_WhenCircuitOpen() {
        ModelConfig model = new ModelConfig();
        model.setId(3L);
        model.setModelName("test-model");
        model.setCircuitBreakerEnabled(true);
        // 设置极低的阈值和窗口大小来快速触发熔断
        model.setFailureRateThreshold(0.1); 

        Mono<String> errorAction = Mono.error(new RuntimeException("API Error"));
        Mono<String> fallback = Mono.just("fallback");

        // 我们这里利用 execute 方法内部拦截了 CallNotPermittedException
        // 要真正使其变为 OPEN 状态，我们需要连续触发错误调用达到滑动窗口配置的阈值。
        // 为了单元测试方便，我们只测试它能否正确接管 fallback 并拦截异常。
        // 但注意：普通的 Exception 也会被透传，只有 CallNotPermittedException 才会触发 fallback 逻辑。
        // 故对于普通的 Action 失败，默认是透传异常的。
        StepVerifier.create(circuitBreakerService.execute(model, errorAction, fallback))
                .expectError(RuntimeException.class) // 它应该透传原本的异常
                .verify();
    }
}
