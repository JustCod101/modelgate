package com.modelgate.server.service;

import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelHealth;
import com.modelgate.server.domain.entity.ModelProvider;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.ModelHealthRepository;
import com.modelgate.server.repository.ModelProviderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.ResponseEntity;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ModelHealthServiceTest {

    private ModelHealthService modelHealthService;

    @Mock
    private ReactiveRedisTemplate<String, String> redisTemplate;
    @Mock
    private ReactiveValueOperations<String, String> valueOperations;
    @Mock
    private ModelConfigRepository modelConfigRepository;
    @Mock
    private ModelProviderRepository providerRepository;
    @Mock
    private ModelHealthRepository healthRepository;
    @Mock
    private AlertService alertService;
    
    @Mock
    private WebClient.Builder webClientBuilder;
    @Mock
    private WebClient webClient;
    @Mock
    private WebClient.RequestHeadersUriSpec<?> requestHeadersUriSpec;
    @Mock
    private WebClient.RequestHeadersSpec<?> requestHeadersSpec;
    @Mock
    private WebClient.ResponseSpec responseSpec;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MockitoAnnotations.openMocks(this);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.set(anyString(), anyString(), any(Duration.class))).thenReturn(Mono.just(true));
        
        when(webClientBuilder.build()).thenReturn(webClient);
        when(webClient.get()).thenReturn((WebClient.RequestHeadersUriSpec) requestHeadersUriSpec);
        when(requestHeadersUriSpec.uri(anyString())).thenReturn((WebClient.RequestHeadersSpec) requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.toBodilessEntity()).thenReturn(Mono.just(ResponseEntity.ok().build()));

        // Mocks for save
        when(healthRepository.save(any(ModelHealth.class))).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        modelHealthService = new ModelHealthService(
                redisTemplate, modelConfigRepository, providerRepository,
                healthRepository, alertService, webClientBuilder
        );
    }

    @Test
    void isHealthy_WhenRedisHasKey_ShouldReturnTrue() {
        when(valueOperations.get("health:1")).thenReturn(Mono.just("1"));

        StepVerifier.create(modelHealthService.isHealthy(1L))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void isHealthy_WhenRedisHasZero_ShouldReturnFalse() {
        when(valueOperations.get("health:2")).thenReturn(Mono.just("0"));

        StepVerifier.create(modelHealthService.isHealthy(2L))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void isHealthy_WhenRedisEmpty_ShouldReturnTrueAsDefault() {
        when(valueOperations.get("health:3")).thenReturn(Mono.empty());

        StepVerifier.create(modelHealthService.isHealthy(3L))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void scheduledHealthCheck_Success_ShouldMarkHealthy() {
        ModelConfig model = new ModelConfig();
        model.setId(10L);
        model.setModelName("test-model");
        model.setProviderId(100L);

        ModelProvider provider = new ModelProvider();
        provider.setId(100L);
        provider.setHealthCheckUrl("http://api.test/health");

        when(modelConfigRepository.findAllActive()).thenReturn(Flux.just(model));
        when(providerRepository.findById(100L)).thenReturn(Mono.just(provider));

        modelHealthService.scheduledHealthCheck();

        // 验证是否调用了标记健康的 Redis 操作
        verify(valueOperations, timeout(1000)).set(eq("health:10"), eq("1"), any(Duration.class));
        verify(healthRepository, timeout(1000)).save(argThat(h -> h.getIsHealthy() && h.getModelConfigId().equals(10L)));
    }

    @Test
    void scheduledHealthCheck_Failure_ShouldRecordAndNotAlertUntilThreshold() {
        ModelConfig model = new ModelConfig();
        model.setId(20L);
        model.setModelName("fail-model");
        model.setProviderId(200L);

        ModelProvider provider = new ModelProvider();
        provider.setId(200L);
        provider.setBaseUrl("http://api.fail"); // test fallback to baseUrl

        when(modelConfigRepository.findAllActive()).thenReturn(Flux.just(model));
        when(providerRepository.findById(200L)).thenReturn(Mono.just(provider));
        when(responseSpec.toBodilessEntity()).thenReturn(Mono.error(new RuntimeException("Connection Refused")));

        // 第一次失败
        modelHealthService.scheduledHealthCheck();
        
        // 验证仅仅持久化了健康检查失败的记录，但没有将其在 Redis 标记为不健康（"0"），也没有发送告警
        verify(healthRepository, timeout(1000)).save(argThat(h -> !h.getIsHealthy() && h.getModelConfigId().equals(20L)));
        verify(valueOperations, never()).set(eq("health:20"), eq("0"), any(Duration.class));
        verify(alertService, never()).sendAlert(any(), anyString());

        // 为了测试连续失败触发熔断，我们手动调用 2 次
        modelHealthService.scheduledHealthCheck(); // 第 2 次失败
        modelHealthService.scheduledHealthCheck(); // 第 3 次失败

        // 第 3 次失败时，应该将其标记为不健康并发送告警
        verify(valueOperations, timeout(1000)).set(eq("health:20"), eq("0"), any(Duration.class));
        verify(alertService, timeout(1000)).sendAlert(any(), contains("连续 3 次健康检查失败"));
    }
}
