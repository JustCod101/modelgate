package com.modelgate.server.service;

import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelHealth;
import com.modelgate.server.domain.entity.ModelProvider;
import com.modelgate.server.domain.enums.AlertSeverity;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.ModelHealthRepository;
import com.modelgate.server.repository.ModelProviderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 模型健康检查服务 — 30s 定时探测所有活跃模型
 *
 * 健康检查机制：
 * 1. 每 30s 遍历所有活跃模型，向上游发送轻量级探测请求
 * 2. 结果写入 Redis (TTL 2min)，供路由引擎实时过滤
 * 3. 连续失败 3 次 → 标记为不健康，触发告警
 * 4. 健康记录持久化到 model_health 表
 *
 * Redis Key: health:{modelId} → "1"(健康) / "0"(不健康)
 */
@Service
public class ModelHealthService {

    private static final Logger log = LoggerFactory.getLogger(ModelHealthService.class);

    private static final String HEALTH_KEY_PREFIX = "health:";
    /** Redis 健康状态 TTL：2 分钟 */
    private static final Duration HEALTH_TTL = Duration.ofMinutes(2);
    /** 连续失败阈值 */
    private static final int MAX_CONSECUTIVE_FAILURES = 3;
    /** 健康检查超时 */
    private static final Duration CHECK_TIMEOUT = Duration.ofSeconds(10);

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ModelConfigRepository modelConfigRepository;
    private final ModelProviderRepository providerRepository;
    private final ModelHealthRepository healthRepository;
    private final AlertService alertService;
    private final WebClient.Builder webClientBuilder;

    /** 连续失败计数器：modelId → consecutiveFailures */
    private final ConcurrentMap<Long, Integer> failureCounters = new ConcurrentHashMap<>();

    public ModelHealthService(ReactiveRedisTemplate<String, String> redisTemplate,
                              ModelConfigRepository modelConfigRepository,
                              ModelProviderRepository providerRepository,
                              ModelHealthRepository healthRepository,
                              AlertService alertService,
                              WebClient.Builder webClientBuilder) {
        this.redisTemplate = redisTemplate;
        this.modelConfigRepository = modelConfigRepository;
        this.providerRepository = providerRepository;
        this.healthRepository = healthRepository;
        this.alertService = alertService;
        this.webClientBuilder = webClientBuilder;
    }

    /**
     * 查询模型是否健康（路由引擎调用）
     *
     * @param modelId 模型配置 ID
     * @return true=健康, false=不健康, 无记录默认健康
     */
    public Mono<Boolean> isHealthy(Long modelId) {
        return redisTemplate.opsForValue()
                .get(HEALTH_KEY_PREFIX + modelId)
                .map("1"::equals)
                .defaultIfEmpty(true);
    }

    /**
     * 定时健康检查 — 每 30 秒执行一次
     *
     * 遍历所有活跃模型，向上游提供商发送探测请求
     */
    @Scheduled(fixedRate = 30_000, initialDelay = 10_000)
    public void scheduledHealthCheck() {
        log.debug("开始定时健康检查...");

        modelConfigRepository.findAllActive()
                .flatMap(model ->
                        providerRepository.findById(model.getProviderId())
                                .flatMap(provider -> checkModel(model, provider))
                                .onErrorResume(e -> {
                                    log.warn("健康检查异常 model={}: {}", model.getModelName(), e.getMessage());
                                    return handleFailure(model, e.getMessage());
                                })
                )
                .subscribe(
                        null,
                        e -> log.error("定时健康检查执行失败: {}", e.getMessage())
                );
    }

    /**
     * 探测单个模型
     *
     * 优先使用 provider 配置的 healthCheckUrl，
     * 否则对上游端点发 HEAD 请求
     */
    private Mono<Void> checkModel(ModelConfig model, ModelProvider provider) {
        String checkUrl = provider.getHealthCheckUrl();
        if (checkUrl == null || checkUrl.isBlank()) {
            // 无专用健康检查端点，使用 base URL
            checkUrl = provider.getBaseUrl().replaceAll("/+$", "");
        }

        long startTime = System.currentTimeMillis();

        return webClientBuilder.build()
                .get()
                .uri(checkUrl)
                .retrieve()
                .toBodilessEntity()
                .timeout(CHECK_TIMEOUT)
                .flatMap(resp -> {
                    long latency = System.currentTimeMillis() - startTime;
                    return handleSuccess(model, latency);
                })
                .onErrorResume(e -> {
                    return handleFailure(model, e.getMessage());
                });
    }

    /**
     * 健康检查成功：重置失败计数器，标记健康
     */
    private Mono<Void> handleSuccess(ModelConfig model, long latencyMs) {
        Long modelId = model.getId();

        // 如果之前有连续失败，记录恢复
        Integer prevFailures = failureCounters.put(modelId, 0);
        if (prevFailures != null && prevFailures >= MAX_CONSECUTIVE_FAILURES) {
            log.info("模型恢复健康 model={} latency={}ms", model.getModelName(), latencyMs);
        }

        return markHealthy(modelId, latencyMs)
                .then(persistHealthRecord(model, true, (int) latencyMs, null));
    }

    /**
     * 健康检查失败：累加失败计数器，连续失败 >= 3 次标记不健康
     */
    private Mono<Void> handleFailure(ModelConfig model, String errorMessage) {
        Long modelId = model.getId();
        int failures = failureCounters.merge(modelId, 1, Integer::sum);

        log.warn("模型健康检查失败 model={} consecutiveFailures={} error={}",
                model.getModelName(), failures, errorMessage);

        if (failures >= MAX_CONSECUTIVE_FAILURES) {
            // 连续失败达到阈值，标记为不健康
            return markUnhealthy(modelId, errorMessage)
                    .then(persistHealthRecord(model, false, null, errorMessage))
                    .then(Mono.defer(() -> {
                        // 仅在刚达到阈值时触发一次告警（避免重复告警）
                        if (failures == MAX_CONSECUTIVE_FAILURES) {
                            String alertMsg = String.format(
                                    "模型 [%s] 连续 %d 次健康检查失败，已标记为不健康。最后错误: %s",
                                    model.getModelName(), failures, errorMessage);
                            return alertService.sendAlert(AlertSeverity.WARNING, alertMsg);
                        }
                        return Mono.empty();
                    }));
        }

        // 未达阈值，仅记录但不改变健康状态
        return persistHealthRecord(model, true, null, errorMessage);
    }

    /**
     * 标记模型健康 → Redis health:{modelId} = "1", TTL 2min
     */
    private Mono<Void> markHealthy(Long modelId, long latencyMs) {
        return redisTemplate.opsForValue()
                .set(HEALTH_KEY_PREFIX + modelId, "1", HEALTH_TTL)
                .then()
                .doOnSuccess(v -> log.debug("标记模型健康 modelId={} latency={}ms", modelId, latencyMs));
    }

    /**
     * 标记模型不健康 → Redis health:{modelId} = "0", TTL 2min
     */
    private Mono<Void> markUnhealthy(Long modelId, String errorMessage) {
        return redisTemplate.opsForValue()
                .set(HEALTH_KEY_PREFIX + modelId, "0", HEALTH_TTL)
                .then()
                .doOnSuccess(v -> log.warn("标记模型不健康 modelId={} error={}", modelId, errorMessage));
    }

    /**
     * 持久化健康检查记录到 model_health 表
     */
    private Mono<Void> persistHealthRecord(ModelConfig model, boolean healthy,
                                            Integer latencyMs, String errorMessage) {
        int consecutiveFailures = failureCounters.getOrDefault(model.getId(), 0);

        ModelHealth health = new ModelHealth();
        health.setModelConfigId(model.getId());
        health.setCheckTime(Instant.now());
        health.setIsHealthy(healthy);
        health.setLatencyMs(latencyMs);
        health.setErrorMessage(errorMessage);
        health.setConsecutiveFailures(consecutiveFailures);

        return healthRepository.save(health)
                .then()
                .onErrorResume(e -> {
                    log.warn("持久化健康记录失败 model={}: {}", model.getModelName(), e.getMessage());
                    return Mono.empty();
                });
    }
}
