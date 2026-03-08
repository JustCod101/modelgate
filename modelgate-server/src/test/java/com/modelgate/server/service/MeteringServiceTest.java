package com.modelgate.server.service;

import com.modelgate.server.config.GatewayMetrics;
import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.RequestLog;
import com.modelgate.server.repository.RequestLogRepository;
import com.modelgate.server.router.RoutingDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.redis.core.ReactiveHashOperations;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MeteringServiceTest {

    private MeteringService meteringService;

    @Mock
    private ReactiveRedisTemplate<String, String> redisTemplate;
    
    @Mock
    private ReactiveHashOperations<String, Object, Object> hashOperations;
    
    @Mock
    private ReactiveValueOperations<String, String> valueOperations;

    @Mock
    private RequestLogRepository requestLogRepository;

    @Mock
    private GatewayMetrics metrics;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MockitoAnnotations.openMocks(this);

        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        // Mock redis increments and expires
        when(hashOperations.increment(anyString(), anyString(), anyDouble())).thenReturn(Mono.just(1.0));
        when(hashOperations.increment(anyString(), anyString(), anyLong())).thenReturn(Mono.just(1L));
        when(valueOperations.increment(anyString(), anyLong())).thenReturn(Mono.just(1L));
        when(valueOperations.increment(anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(Mono.just(true));

        meteringService = new MeteringService(redisTemplate, requestLogRepository, metrics);
        // 初始化缓冲流，为了简单起见，在测试中不强制测 saveAll，而是验证上报与指标逻辑。
        // meteringService.init(); 
    }

    @Test
    void record_Success_NonStream() {
        ChatCompletionRequest request = new ChatCompletionRequest();
        request.setModel("gpt-3.5-turbo");

        ChatCompletionResponse response = new ChatCompletionResponse();
        ChatCompletionResponse.Usage usage = new ChatCompletionResponse.Usage();
        usage.setPromptTokens(100);
        usage.setCompletionTokens(50);
        response.setUsage(usage);

        ModelConfig model = new ModelConfig();
        model.setId(1L);
        model.setModelName("gpt-3.5-turbo");
        model.setInputPricePerMtok(150);   // 150 cents / 1M
        model.setOutputPricePerMtok(200);  // 200 cents / 1M

        RoutingDecision decision = new RoutingDecision(model, 10L, "TEST");
        decision.setTenantId(1L);
        decision.setApiKeyId(100L);

        StepVerifier.create(meteringService.record(request, response, decision, 120L))
                .verifyComplete();

        // cost = (100 * 150 + 50 * 200) / 1,000,000 = (15000 + 10000) / 1,000,000 = 0 
        // （由于是向下取整，单位是分，这里算出来是 0 分）
        
        verify(metrics).recordRequest("1", "gpt-3.5-turbo", "200");
        verify(metrics).recordTokens("1", "gpt-3.5-turbo", 100, 50);
        verify(metrics).recordLatency("gpt-3.5-turbo", 120L);
        verify(metrics).recordCost("1", "gpt-3.5-turbo", 0);

        verify(hashOperations).increment(anyString(), eq("prompt"), eq(100L));
        verify(hashOperations).increment(anyString(), eq("completion"), eq(50L));
    }

    @Test
    void recordStream_Success() {
        ChatCompletionRequest request = new ChatCompletionRequest();
        request.setModel("gpt-4");

        ModelConfig model = new ModelConfig();
        model.setId(2L);
        model.setModelName("gpt-4");
        // 为了使算出来的 cost > 0，设置高一点的价格
        model.setInputPricePerMtok(30000);  // 30,000 分 / 1M 
        model.setOutputPricePerMtok(60000); // 60,000 分 / 1M

        RoutingDecision decision = new RoutingDecision(model, 20L, "TEST");
        decision.setTenantId(2L);

        int promptTokens = 500;
        int completionTokens = 1000;
        // cost = (500*30000 + 1000*60000)/1000000 = (15000000 + 60000000)/1000000 = 75000000 / 1000000 = 75 分

        StepVerifier.create(meteringService.recordStream(request, decision, promptTokens, completionTokens, 50L, 2000L))
                .verifyComplete();

        verify(metrics).recordRequest("2", "gpt-4", "200");
        verify(metrics).recordTokens("2", "gpt-4", 500, 1000);
        verify(metrics).recordTtft("gpt-4", 50L);
        verify(metrics).recordLatency("gpt-4", 2000L);
        verify(metrics).recordCost("2", "gpt-4", 75);

        verify(valueOperations).increment(anyString(), eq(75L));
    }
}
