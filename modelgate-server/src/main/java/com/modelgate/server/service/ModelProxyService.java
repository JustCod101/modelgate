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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 模型代理服务 — 核心转发逻辑，负责协议转换 + SSE 流式透传
 *
 * 职责：
 * 1. 根据 RoutingDecision 选取对应 ModelAdapter
 * 2. 将统一 OpenAI 请求转换为上游提供商格式
 * 3. 通过 WebClient 发起非阻塞调用
 * 4. 将上游响应转回 OpenAI 格式返回
 * 5. 超时控制 (per-model) + 指数退避重试（最多 2 次，仅重试 5xx / 超时）
 * 6. 流式场景精确记录 TTFT（首 Token 延迟）和总延迟
 */
@Service
public class ModelProxyService {

    private static final Logger log = LoggerFactory.getLogger(ModelProxyService.class);

    /** 默认超时 60 秒 */
    private static final int DEFAULT_TIMEOUT_MS = 60_000;

    private final WebClient.Builder webClientBuilder;
    private final ModelAdapterFactory adapterFactory;
    private final ModelProviderRepository providerRepository;
    private final ObjectMapper objectMapper;

    public ModelProxyService(WebClient.Builder webClientBuilder,
                             ModelAdapterFactory adapterFactory,
                             ModelProviderRepository providerRepository,
                             ObjectMapper objectMapper) {
        this.webClientBuilder = webClientBuilder;
        this.adapterFactory = adapterFactory;
        this.providerRepository = providerRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * 非流式 Chat 请求
     */
    public Mono<ChatCompletionResponse> chat(ChatCompletionRequest request,
                                              RoutingDecision decision) {
        ModelConfig model = decision.getModel();

        return providerRepository.findById(model.getProviderId())
                .switchIfEmpty(Mono.error(new RuntimeException("提供商不存在: " + model.getProviderId())))
                .flatMap(provider -> {
                    ModelAdapter adapter = getAdapter(provider);
                    String endpoint = adapter.getChatEndpoint(provider, model);
                    Object body = adapter.convertRequest(request, model);
                    Duration timeout = getTimeout(model);

                    long startTime = System.currentTimeMillis();

                    return webClientBuilder.build()
                            .post()
                            .uri(endpoint)
                            .headers(headers -> adapter.setHeaders(headers, provider, model))
                            .bodyValue(body)
                            .retrieve()
                            .onStatus(HttpStatusCode::is4xxClientError, resp ->
                                    resp.bodyToMono(String.class)
                                            .flatMap(b -> Mono.error(new RuntimeException(
                                                    "上游 4xx 错误 [" + resp.statusCode() + "]: " + b))))
                            .bodyToMono(String.class)
                            .timeout(timeout)
                            .map(responseBody -> {
                                long latency = System.currentTimeMillis() - startTime;
                                log.info("非流式请求完成 model={} upstream={} latency={}ms",
                                        model.getModelName(), model.getUpstreamModel(), latency);
                                return adapter.parseResponse(responseBody);
                            })
                            .retryWhen(retrySpec());
                });
    }

    /**
     * SSE 流式 Chat 请求
     *
     * 关键点：
     * - 记录首 Token 延迟 (TTFT)
     * - 逐 chunk 协议转换并透传
     * - 流结束后记录总延迟
     */
    public Flux<ServerSentEvent<String>> streamChat(ChatCompletionRequest request,
                                                     RoutingDecision decision) {
        ModelConfig model = decision.getModel();

        return providerRepository.findById(model.getProviderId())
                .switchIfEmpty(Mono.error(new RuntimeException("提供商不存在: " + model.getProviderId())))
                .flatMapMany(provider -> {
                    ModelAdapter adapter = getAdapter(provider);
                    String endpoint = adapter.getChatEndpoint(provider, model);
                    Object body = adapter.convertStreamRequest(request, model);
                    Duration timeout = getTimeout(model);

                    long startTime = System.currentTimeMillis();
                    AtomicBoolean firstChunk = new AtomicBoolean(true);
                    AtomicLong ttft = new AtomicLong(0);

                    return webClientBuilder.build()
                            .post()
                            .uri(endpoint)
                            .headers(headers -> adapter.setHeaders(headers, provider, model))
                            .bodyValue(body)
                            .retrieve()
                            .onStatus(HttpStatusCode::is4xxClientError, resp ->
                                    resp.bodyToMono(String.class)
                                            .flatMap(b -> Mono.error(new RuntimeException(
                                                    "上游 4xx 错误 [" + resp.statusCode() + "]: " + b))))
                            .bodyToFlux(String.class)
                            .timeout(timeout)
                            .filter(line -> !line.isBlank())
                            .concatMap(line -> {
                                // 处理 SSE data 行：可能带 "data: " 前缀
                                String dataLine = line.startsWith("data: ") ? line.substring(6) : line;
                                dataLine = dataLine.trim();

                                // 记录 TTFT
                                if (firstChunk.compareAndSet(true, false)) {
                                    ttft.set(System.currentTimeMillis() - startTime);
                                    log.info("流式首 Token model={} TTFT={}ms",
                                            model.getModelName(), ttft.get());
                                }

                                // 流结束标记
                                if (adapter.isStreamDone(dataLine)) {
                                    return Flux.just(ServerSentEvent.<String>builder()
                                            .data("[DONE]")
                                            .build());
                                }

                                // 协议转换
                                String converted = adapter.convertStreamChunk(dataLine, model);
                                if (converted == null) {
                                    return Flux.empty();  // 跳过不需要的 chunk
                                }

                                return Flux.just(ServerSentEvent.<String>builder()
                                        .data(converted)
                                        .build());
                            })
                            .doOnComplete(() -> {
                                long totalLatency = System.currentTimeMillis() - startTime;
                                log.info("流式请求完成 model={} upstream={} TTFT={}ms totalLatency={}ms",
                                        model.getModelName(), model.getUpstreamModel(),
                                        ttft.get(), totalLatency);
                            })
                            .doOnError(e -> log.error("流式请求异常 model={}: {}",
                                    model.getModelName(), e.getMessage()));
                });
    }

    /**
     * 获取适配器
     */
    private ModelAdapter getAdapter(ModelProvider provider) {
        return adapterFactory.getAdapter(provider.getProtocolType());
    }

    /**
     * 获取 per-model 超时时间
     */
    private Duration getTimeout(ModelConfig model) {
        int timeoutMs = model.getDefaultTimeoutMs() != null
                ? model.getDefaultTimeoutMs()
                : DEFAULT_TIMEOUT_MS;
        return Duration.ofMillis(timeoutMs);
    }

    /**
     * 指数退避重试策略：最多 2 次，仅重试 5xx 和超时错误
     */
    private Retry retrySpec() {
        return Retry.backoff(2, Duration.ofMillis(500))
                .maxBackoff(Duration.ofSeconds(5))
                .filter(throwable -> {
                    // 仅重试 5xx 服务端错误
                    if (throwable instanceof WebClientResponseException ex) {
                        return ex.getStatusCode().is5xxServerError();
                    }
                    // 重试超时异常
                    if (throwable instanceof java.util.concurrent.TimeoutException) {
                        return true;
                    }
                    return false;
                })
                .doBeforeRetry(signal ->
                        log.warn("重试第 {} 次，原因: {}", signal.totalRetries() + 1,
                                signal.failure().getMessage()));
    }
}
