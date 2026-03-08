package com.modelgate.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelgate.server.adapter.ModelAdapter;
import com.modelgate.server.adapter.ModelAdapterFactory;
import com.modelgate.server.domain.dto.ChatCompletionRequest;
import com.modelgate.server.domain.dto.ChatCompletionResponse;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import com.modelgate.server.repository.ModelProviderRepository;
import com.modelgate.server.router.RoutingDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ModelProxyServiceTest {

    private ModelProxyService modelProxyService;

    @Mock
    private WebClient.Builder webClientBuilder;
    @Mock
    private WebClient webClient;
    @Mock
    private WebClient.RequestBodyUriSpec requestBodyUriSpec;
    @Mock
    private WebClient.RequestBodySpec requestBodySpec;
    @Mock
    private WebClient.RequestHeadersSpec<?> requestHeadersSpec;
    @Mock
    private WebClient.ResponseSpec responseSpec;

    @Mock
    private ModelAdapterFactory adapterFactory;
    @Mock
    private ModelAdapter mockAdapter;
    @Mock
    private ModelProviderRepository providerRepository;

    private ObjectMapper objectMapper;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MockitoAnnotations.openMocks(this);
        objectMapper = new ObjectMapper();

        when(webClientBuilder.build()).thenReturn(webClient);
        when(webClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri(anyString())).thenReturn(requestBodySpec);
        
        // Fix for type inference issues in mocking
        when((WebClient.RequestHeadersSpec) requestBodySpec.headers(any())).thenReturn(requestBodySpec);
        when(requestBodySpec.bodyValue(any())).thenReturn(requestHeadersSpec);
        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.onStatus(any(), any())).thenReturn(responseSpec);

        when(adapterFactory.getAdapter(anyString())).thenReturn(mockAdapter);

        modelProxyService = new ModelProxyService(
                webClientBuilder, adapterFactory, providerRepository, objectMapper);
    }

    @Test
    void chat_Success_NonStream() {
        // Prepare test data
        ModelConfig modelConfig = new ModelConfig();
        modelConfig.setId(100L);
        modelConfig.setProviderId(1L);
        modelConfig.setModelName("gpt-4");
        modelConfig.setDefaultTimeoutMs(5000);

        RoutingDecision decision = new RoutingDecision(modelConfig, 10L, "TEST");
        ChatCompletionRequest request = new ChatCompletionRequest();

        ModelProvider provider = new ModelProvider();
        provider.setId(1L);
        provider.setProtocolType("OPENAI_COMPATIBLE");

        ChatCompletionResponse mockResponse = new ChatCompletionResponse();
        mockResponse.setId("chatcmpl-123");

        // Mocks
        when(providerRepository.findById(1L)).thenReturn(Mono.just(provider));
        when(mockAdapter.getChatEndpoint(provider, modelConfig)).thenReturn("http://api.openai.com/v1/chat/completions");
        when(mockAdapter.convertRequest(request, modelConfig)).thenReturn(request); // Mock returning the same object
        
        // Mock WebClient response
        when(responseSpec.bodyToMono(String.class)).thenReturn(Mono.just("{\"id\":\"chatcmpl-123\"}"));
        when(mockAdapter.parseResponse(anyString())).thenReturn(mockResponse);

        // Execute & Verify
        StepVerifier.create(modelProxyService.chat(request, decision))
                .assertNext(response -> assertEquals("chatcmpl-123", response.getId()))
                .verifyComplete();

        verify(mockAdapter).getChatEndpoint(provider, modelConfig);
        verify(mockAdapter).convertRequest(request, modelConfig);
        verify(mockAdapter).parseResponse("{\"id\":\"chatcmpl-123\"}");
    }

    @Test
    void chat_ProviderNotFound_ShouldThrowError() {
        ModelConfig modelConfig = new ModelConfig();
        modelConfig.setProviderId(99L);
        RoutingDecision decision = new RoutingDecision(modelConfig, null, "DEFAULT");
        ChatCompletionRequest request = new ChatCompletionRequest();

        when(providerRepository.findById(99L)).thenReturn(Mono.empty());

        StepVerifier.create(modelProxyService.chat(request, decision))
                .expectErrorMessage("提供商不存在: 99")
                .verify();

        verifyNoInteractions(webClientBuilder);
    }

    @Test
    void streamChat_Success_ShouldReturnServerSentEvents() {
        // Prepare test data
        ModelConfig modelConfig = new ModelConfig();
        modelConfig.setId(200L);
        modelConfig.setProviderId(2L);
        modelConfig.setModelName("claude-3");

        RoutingDecision decision = new RoutingDecision(modelConfig, 20L, "TEST");
        ChatCompletionRequest request = new ChatCompletionRequest();

        ModelProvider provider = new ModelProvider();
        provider.setId(2L);
        provider.setProtocolType("CUSTOM");

        // Mocks
        when(providerRepository.findById(2L)).thenReturn(Mono.just(provider));
        when(mockAdapter.getChatEndpoint(provider, modelConfig)).thenReturn("http://custom.api/stream");
        when(mockAdapter.convertStreamRequest(request, modelConfig)).thenReturn("custom-request-body");
        
        // Mock Stream flux from WebClient
        Flux<String> upstreamFlux = Flux.just(
                "data: {\"delta\":\"Hello\"}",
                "data: {\"delta\":\" World\"}",
                "data: [DONE]"
        );
        when(responseSpec.bodyToFlux(String.class)).thenReturn(upstreamFlux);
        
        // Mock adapter behavior for the stream chunks
        when(mockAdapter.isStreamDone("[DONE]")).thenReturn(true);
        when(mockAdapter.isStreamDone("{\"delta\":\"Hello\"}")).thenReturn(false);
        when(mockAdapter.isStreamDone("{\"delta\":\" World\"}")).thenReturn(false);
        
        when(mockAdapter.convertStreamChunk("{\"delta\":\"Hello\"}", modelConfig)).thenReturn("{\"choices\":[{\"delta\":{\"content\":\"Hello\"}}]}");
        when(mockAdapter.convertStreamChunk("{\"delta\":\" World\"}", modelConfig)).thenReturn("{\"choices\":[{\"delta\":{\"content\":\" World\"}}]}");

        // Execute & Verify
        StepVerifier.create(modelProxyService.streamChat(request, decision))
                .assertNext(sse -> assertEquals("{\"choices\":[{\"delta\":{\"content\":\"Hello\"}}]}", sse.data()))
                .assertNext(sse -> assertEquals("{\"choices\":[{\"delta\":{\"content\":\" World\"}}]}", sse.data()))
                .assertNext(sse -> assertEquals("[DONE]", sse.data()))
                .verifyComplete();

        verify(mockAdapter, times(2)).convertStreamChunk(anyString(), eq(modelConfig));
    }

    @Test
    void streamChat_SkipNullChunks() {
        ModelConfig modelConfig = new ModelConfig();
        modelConfig.setProviderId(3L);
        RoutingDecision decision = new RoutingDecision(modelConfig, null, null);
        ChatCompletionRequest request = new ChatCompletionRequest();
        ModelProvider provider = new ModelProvider();
        provider.setId(3L);

        when(providerRepository.findById(3L)).thenReturn(Mono.just(provider));
        when(responseSpec.bodyToFlux(String.class)).thenReturn(Flux.just("data: ping", "data: [DONE]"));
        
        when(mockAdapter.isStreamDone("ping")).thenReturn(false);
        when(mockAdapter.isStreamDone("[DONE]")).thenReturn(true);
        // Return null to simulate a chunk that should be skipped (e.g. keep-alive ping)
        when(mockAdapter.convertStreamChunk("ping", modelConfig)).thenReturn(null);

        StepVerifier.create(modelProxyService.streamChat(request, decision))
                .assertNext(sse -> assertEquals("[DONE]", sse.data())) // Only [DONE] should be emitted
                .verifyComplete();
    }
}
