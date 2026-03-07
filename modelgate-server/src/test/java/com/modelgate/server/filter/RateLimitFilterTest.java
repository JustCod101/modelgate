package com.modelgate.server.filter;

import com.modelgate.server.common.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private RateLimitFilter filter;
    private ReactiveRedisTemplate<String, String> redisTemplate;
    private GatewayFilterChain chain;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(ReactiveRedisTemplate.class);
        chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter = new RateLimitFilter(redisTemplate);
    }

    @Test
    void filter_NoTenantContext_ShouldPassThrough() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/models").build());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);
        verifyNoInteractions(redisTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void filter_RateLimitAllowed_ShouldPassAndAddHeaders() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions").build());

        TenantContext context = new TenantContext();
        context.setTenantId(1L);
        context.setApiKeyId(10L);
        context.setRateLimitRpm(100);
        context.setKeyRateLimitRpm(50);
        exchange.getAttributes().put(TenantContext.ATTRIBUTE_KEY, context);

        // Mock allowed response from Lua script: { allowed=1, remaining=99, wait_secs=0 }
        List<Long> allowedResult = List.of(1L, 99L, 0L);

        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.just(allowedResult));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        verify(chain).filter(exchange);

        assertEquals("50", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Limit"));
        assertEquals("99", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void filter_TenantRateLimitExceeded_ShouldReturnTooManyRequests() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions").build());

        TenantContext context = new TenantContext();
        context.setTenantId(1L);
        context.setApiKeyId(10L);
        context.setRateLimitRpm(100);
        context.setKeyRateLimitRpm(50);
        exchange.getAttributes().put(TenantContext.ATTRIBUTE_KEY, context);

        // Tenant exceeded
        List<Long> tenantExceededResult = List.of(0L, 0L, 5L);
        // Key allowed
        List<Long> keyAllowedResult = List.of(1L, 49L, 0L);

        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("rate:tenant:1:rpm")), anyList()))
                .thenReturn(Flux.just(tenantExceededResult));
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("rate:key:10:rpm")), anyList()))
                .thenReturn(Flux.just(keyAllowedResult));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exchange.getResponse().getStatusCode());
        assertEquals("100", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Limit"));
        assertEquals("0", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));
        assertEquals("5", exchange.getResponse().getHeaders().getFirst("Retry-After"));

        assertTrue(exchange.getResponse().getBodyAsString().block().contains("Rate limit exceeded"));
        verifyNoInteractions(chain);
    }

    @Test
    @SuppressWarnings("unchecked")
    void filter_KeyRateLimitExceeded_ShouldReturnTooManyRequests() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions").build());

        TenantContext context = new TenantContext();
        context.setTenantId(1L);
        context.setApiKeyId(10L);
        context.setRateLimitRpm(100);
        context.setKeyRateLimitRpm(50);
        exchange.getAttributes().put(TenantContext.ATTRIBUTE_KEY, context);

        // Tenant allowed
        List<Long> tenantAllowedResult = List.of(1L, 99L, 0L);
        // Key exceeded
        List<Long> keyExceededResult = List.of(0L, 0L, 2L);

        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("rate:tenant:1:rpm")), anyList()))
                .thenReturn(Flux.just(tenantAllowedResult));
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of("rate:key:10:rpm")), anyList()))
                .thenReturn(Flux.just(keyExceededResult));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exchange.getResponse().getStatusCode());
        assertEquals("50", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Limit"));
        assertEquals("0", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));
        assertEquals("2", exchange.getResponse().getHeaders().getFirst("Retry-After"));

        assertTrue(exchange.getResponse().getBodyAsString().block().contains("Rate limit exceeded"));
        verifyNoInteractions(chain);
    }

    @Test
    @SuppressWarnings("unchecked")
    void filter_RedisExecutionFails_ShouldDegradeAndPass() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/v1/chat/completions").build());

        TenantContext context = new TenantContext();
        context.setTenantId(1L);
        context.setApiKeyId(10L);
        context.setRateLimitRpm(100);
        context.setKeyRateLimitRpm(50);
        exchange.getAttributes().put(TenantContext.ATTRIBUTE_KEY, context);

        // Mock Redis exception
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyList()))
                .thenReturn(Flux.error(new RuntimeException("Redis connection refused")));

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        // 故障降级，应当放行请求
        verify(chain).filter(exchange);

        // 降级时返回的 fallback limit 会设置为该维度原本的 rate limit 值
        assertEquals("50", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Limit"));
        // 剩余量 fallback 值为 0 
        assertEquals("0", exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining"));
    }
}
