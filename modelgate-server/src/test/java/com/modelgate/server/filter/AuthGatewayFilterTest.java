package com.modelgate.server.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.modelgate.server.common.CryptoUtils;
import com.modelgate.server.common.TenantContext;
import com.modelgate.server.domain.entity.ApiKey;
import com.modelgate.server.domain.entity.Tenant;
import com.modelgate.server.repository.ApiKeyRepository;
import com.modelgate.server.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthGatewayFilterTest {

    private AuthGatewayFilter filter;
    private ReactiveRedisTemplate<String, String> redisTemplate;
    private ReactiveValueOperations<String, String> valueOperations;
    private ApiKeyRepository apiKeyRepository;
    private TenantRepository tenantRepository;
    private GatewayFilterChain chain;
    private ObjectMapper objectMapper;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(ReactiveRedisTemplate.class);
        valueOperations = mock(ReactiveValueOperations.class);
        apiKeyRepository = mock(ApiKeyRepository.class);
        tenantRepository = mock(TenantRepository.class);
        chain = mock(GatewayFilterChain.class);
        
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter = new AuthGatewayFilter(redisTemplate, apiKeyRepository, tenantRepository, objectMapper);
    }

    @Test
    void filter_PublicPath_ShouldPassThrough() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator/health").build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);
        verifyNoInteractions(apiKeyRepository, tenantRepository, redisTemplate);
    }

    @Test
    void filter_MissingAuthHeader_ShouldReturnUnauthorized() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions").build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verifyNoInteractions(chain);
    }

    @Test
    void filter_InvalidAuthHeaderFormat_ShouldReturnUnauthorized() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Basic base64stuff")
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verifyNoInteractions(chain);
    }

    @Test
    void filter_ValidApiKey_HitCache_ShouldSuccess() throws JsonProcessingException {
        String apiKey = "mg-test-key";
        String keyHash = CryptoUtils.sha256(apiKey);
        TenantContext context = new TenantContext();
        context.setApiKeyId(1L);
        context.setTenantId(1L);
        context.setKeyStatus("ACTIVE");
        context.setTenantStatus("ACTIVE");
        
        String contextJson = objectMapper.writeValueAsString(context);

        when(valueOperations.get("auth:key:" + keyHash)).thenReturn(Mono.just(contextJson));
        when(apiKeyRepository.updateLastUsed(1L)).thenReturn(Mono.just(1));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);
        TenantContext capturedContext = exchange.getAttribute(TenantContext.ATTRIBUTE_KEY);
        assertNotNull(capturedContext);
        assertEquals(1L, capturedContext.getApiKeyId());
        
        // Wait a bit for async updateLastUsed to be triggered (it uses subscribeOn)
        // In a real unit test, we might need a more robust way to verify async calls if they are fire-and-forget
        // But here we just verify it was called.
        verify(apiKeyRepository, timeout(100)).updateLastUsed(1L);
    }

    @Test
    void filter_ValidApiKey_MissCache_HitDb_ShouldSuccess() throws JsonProcessingException {
        String apiKey = "mg-test-key";
        String keyHash = CryptoUtils.sha256(apiKey);
        
        ApiKey apiKeyEntity = new ApiKey();
        apiKeyEntity.setId(1L);
        apiKeyEntity.setTenantId(1L);
        apiKeyEntity.setStatus("ACTIVE");
        apiKeyEntity.setKeyHash(keyHash);

        Tenant tenantEntity = new Tenant();
        tenantEntity.setId(1L);
        tenantEntity.setStatus("ACTIVE");
        tenantEntity.setName("Test Tenant");

        when(valueOperations.get(anyString())).thenReturn(Mono.empty());
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Mono.just(apiKeyEntity));
        when(tenantRepository.findById(1L)).thenReturn(Mono.just(tenantEntity));
        when(valueOperations.set(anyString(), anyString(), any(Duration.class))).thenReturn(Mono.just(true));
        when(apiKeyRepository.updateLastUsed(1L)).thenReturn(Mono.just(1));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);
        verify(valueOperations).set(eq("auth:key:" + keyHash), anyString(), any(Duration.class));
        
        TenantContext capturedContext = exchange.getAttribute(TenantContext.ATTRIBUTE_KEY);
        assertNotNull(capturedContext);
        assertEquals(1L, capturedContext.getTenantId());
    }

    @Test
    void filter_InvalidApiKey_ShouldReturnUnauthorized() {
        String apiKey = "mg-invalid-key";
        String keyHash = CryptoUtils.sha256(apiKey);

        when(valueOperations.get(anyString())).thenReturn(Mono.empty());
        when(apiKeyRepository.findByKeyHash(keyHash)).thenReturn(Mono.empty());

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        verifyNoInteractions(chain);
    }

    @Test
    void filter_InactiveApiKey_ShouldReturnUnauthorized() throws JsonProcessingException {
        String apiKey = "mg-inactive-key";
        String keyHash = CryptoUtils.sha256(apiKey);
        TenantContext context = new TenantContext();
        context.setKeyStatus("REVOKED");
        context.setTenantStatus("ACTIVE");
        
        String contextJson = objectMapper.writeValueAsString(context);
        when(valueOperations.get(anyString())).thenReturn(Mono.just(contextJson));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("API key is REVOKED"));
    }

    @Test
    void filter_InactiveTenant_ShouldReturnForbidden() throws JsonProcessingException {
        String apiKey = "mg-test-key";
        String keyHash = CryptoUtils.sha256(apiKey);
        TenantContext context = new TenantContext();
        context.setKeyStatus("ACTIVE");
        context.setTenantStatus("SUSPENDED");
        
        String contextJson = objectMapper.writeValueAsString(context);
        when(valueOperations.get(anyString())).thenReturn(Mono.just(contextJson));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("Tenant is SUSPENDED"));
    }

    @Test
    void filter_ExpiredApiKey_ShouldReturnUnauthorized() throws JsonProcessingException {
        String apiKey = "mg-expired-key";
        String keyHash = CryptoUtils.sha256(apiKey);
        TenantContext context = new TenantContext();
        context.setKeyStatus("ACTIVE");
        context.setTenantStatus("ACTIVE");
        context.setExpiresAt(Instant.now().minus(Duration.ofHours(1)));
        
        String contextJson = objectMapper.writeValueAsString(context);
        when(valueOperations.get(anyString())).thenReturn(Mono.just(contextJson));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                        .build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("API key expired"));
    }
}
