package com.modelgate.server.service;

import com.modelgate.server.domain.entity.ModelConfig;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 熔断器管理服务 — 基于 Resilience4j，为每个模型维护独立的熔断器实例
 *
 * 熔断策略：
 * - 滑动窗口（COUNT_BASED），窗口大小 20
 * - 失败率 > failureRateThreshold → 打开熔断器
 * - 慢调用（> slowCallThresholdMs）占比 > 80% → 打开熔断器
 * - 熔断打开后等待 30s → 半开（允许 3 次探测请求）
 * - 状态变更时推送告警通知
 */
@Service
public class CircuitBreakerService {

    // TODO: ConcurrentMap<Long, CircuitBreaker> 存储模型级熔断器实例
    // TODO: 注入 AlertService（状态变更时发送告警）

    /**
     * 获取或创建指定模型的熔断器
     */
    // TODO: getOrCreate(ModelConfig model) → CircuitBreaker
    //   - 从 model 的熔断配置字段读取参数
    //   - 注册 onStateTransition 事件监听器
    //   - 熔断打开时触发 alertService.sendAlert()

    /**
     * 执行带熔断保护的模型调用
     *
     * @param model    目标模型
     * @param action   正常调用链路
     * @param fallback 熔断打开时的降级链路
     */
    public <T> Mono<T> execute(ModelConfig model, Mono<T> action, Mono<T> fallback) {
        // TODO: 获取熔断器实例
        // TODO: tryAcquirePermission() 检查是否放行
        // TODO: 放行 → 执行 action，记录 onSuccess / onError
        // TODO: 拒绝 → 执行 fallback
        return action;
    }
}
