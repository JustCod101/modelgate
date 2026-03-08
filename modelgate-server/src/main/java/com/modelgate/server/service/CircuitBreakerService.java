package com.modelgate.server.service;

import com.modelgate.server.config.GatewayMetrics;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.enums.AlertSeverity;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 熔断器管理服务 — 基于 Resilience4j，为每个模型维护独立的熔断器实例
 *
 * 熔断策略：
 * - 滑动窗口（COUNT_BASED），窗口大小 20
 * - 失败率 > 50% (可从 ModelConfig 覆盖) → 打开熔断器
 * - 慢调用（> slowCallThresholdMs）占比 > 80% → 打开熔断器
 * - 熔断打开后等待 30s → 半开（允许 3 次探测请求）
 * - 状态变更时推送告警通知 + 上报 Micrometer 指标
 */
@Service
public class CircuitBreakerService {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerService.class);

    /** 默认失败率阈值 */
    private static final float DEFAULT_FAILURE_RATE = 50.0f;
    /** 默认慢调用阈值（毫秒） */
    private static final int DEFAULT_SLOW_CALL_THRESHOLD_MS = 10_000;
    /** 慢调用占比阈值 */
    private static final float SLOW_CALL_RATE_THRESHOLD = 80.0f;
    /** 滑动窗口大小 */
    private static final int SLIDING_WINDOW_SIZE = 20;
    /** 熔断打开后等待时间 */
    private static final int WAIT_DURATION_SECONDS = 30;
    /** 半开状态允许的探测请求数 */
    private static final int PERMITTED_CALLS_IN_HALF_OPEN = 3;

    private final ConcurrentMap<Long, CircuitBreaker> circuitBreakerMap = new ConcurrentHashMap<>();
    private final AlertService alertService;
    private final GatewayMetrics metrics;

    public CircuitBreakerService(AlertService alertService, GatewayMetrics metrics) {
        this.alertService = alertService;
        this.metrics = metrics;
    }

    /**
     * 获取或创建指定模型的熔断器
     *
     * @param model 模型配置，从中读取熔断参数
     * @return 该模型对应的 CircuitBreaker 实例
     */
    public CircuitBreaker getOrCreate(ModelConfig model) {
        return circuitBreakerMap.computeIfAbsent(model.getId(), id -> {
            CircuitBreakerConfig config = buildConfig(model);
            CircuitBreaker cb = CircuitBreakerRegistry.of(config)
                    .circuitBreaker("model-" + id);

            // 注册状态变更事件监听器
            cb.getEventPublisher().onStateTransition(event -> {
                String fromState = event.getStateTransition().getFromState().name();
                String toState = event.getStateTransition().getToState().name();
                String modelName = model.getModelName();

                log.warn("熔断器状态变更 model={} {} → {}", modelName, fromState, toState);
                metrics.recordCircuitBreakerState(modelName, toState);

                // 熔断打开时触发告警
                if ("OPEN".equals(toState)) {
                    String alertMsg = String.format("模型 [%s] 熔断器打开: %s → %s",
                            modelName, fromState, toState);
                    alertService.sendAlert(AlertSeverity.CRITICAL, alertMsg)
                            .subscribe(
                                    null,
                                    e -> log.error("发送熔断告警失败: {}", e.getMessage())
                            );
                }

                // 熔断关闭时记录恢复
                if ("CLOSED".equals(toState)) {
                    String alertMsg = String.format("模型 [%s] 熔断器恢复: %s → %s",
                            modelName, fromState, toState);
                    alertService.sendAlert(AlertSeverity.INFO, alertMsg)
                            .subscribe(
                                    null,
                                    e -> log.error("发送恢复告警失败: {}", e.getMessage())
                            );
                }
            });

            log.info("创建熔断器 model={} failureRate={}% slowCallThreshold={}ms",
                    model.getModelName(),
                    config.getFailureRateThreshold(),
                    config.getSlowCallDurationThreshold().toMillis());
            return cb;
        });
    }

    /**
     * 执行带熔断保护的模型调用
     *
     * @param model    目标模型
     * @param action   正常调用链路
     * @param fallback 熔断打开时的降级链路
     */
    public <T> Mono<T> execute(ModelConfig model, Mono<T> action, Mono<T> fallback) {
        // 未启用熔断，直接执行
        if (model.getCircuitBreakerEnabled() == null || !model.getCircuitBreakerEnabled()) {
            return action;
        }

        CircuitBreaker cb = getOrCreate(model);

        return action
                .transformDeferred(CircuitBreakerOperator.of(cb))
                .onErrorResume(io.github.resilience4j.circuitbreaker.CallNotPermittedException.class,
                        e -> {
                            log.warn("熔断器拒绝请求 model={}, 执行降级", model.getModelName());
                            return fallback;
                        });
    }

    /**
     * 查询熔断器当前状态
     *
     * @param modelId 模型 ID
     * @return 状态字符串：CLOSED / OPEN / HALF_OPEN，未注册返回 UNKNOWN
     */
    public String getState(Long modelId) {
        CircuitBreaker cb = circuitBreakerMap.get(modelId);
        return cb != null ? cb.getState().name() : "UNKNOWN";
    }

    /**
     * 重置指定模型的熔断器
     */
    public void reset(Long modelId) {
        CircuitBreaker cb = circuitBreakerMap.get(modelId);
        if (cb != null) {
            cb.reset();
            log.info("熔断器已重置 modelId={}", modelId);
        }
    }

    /**
     * 根据 ModelConfig 构建熔断器配置
     */
    private CircuitBreakerConfig buildConfig(ModelConfig model) {
        float failureRate = model.getFailureRateThreshold() != null
                ? model.getFailureRateThreshold().floatValue() * 100  // 0.5 → 50%
                : DEFAULT_FAILURE_RATE;

        int slowCallMs = model.getSlowCallThresholdMs() != null
                ? model.getSlowCallThresholdMs()
                : DEFAULT_SLOW_CALL_THRESHOLD_MS;

        return CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(SLIDING_WINDOW_SIZE)
                .failureRateThreshold(failureRate)
                .slowCallDurationThreshold(Duration.ofMillis(slowCallMs))
                .slowCallRateThreshold(SLOW_CALL_RATE_THRESHOLD)
                .waitDurationInOpenState(Duration.ofSeconds(WAIT_DURATION_SECONDS))
                .permittedNumberOfCallsInHalfOpenState(PERMITTED_CALLS_IN_HALF_OPEN)
                .minimumNumberOfCalls(5)  // 至少 5 次调用才开始计算
                .build();
    }
}
