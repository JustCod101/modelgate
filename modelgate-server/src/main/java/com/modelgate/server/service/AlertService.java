package com.modelgate.server.service;

import com.modelgate.server.domain.enums.AlertSeverity;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * 告警服务 — 统一告警入口
 *
 * 告警场景：
 * - MODEL_DOWN:     模型健康检查失败 / 熔断器打开
 * - BUDGET_EXCEED:  租户月预算超额（80% / 100%）
 * - ERROR_RATE:     错误率在时间窗口内飙升
 * - LATENCY_SPIKE:  延迟突增超过阈值
 * - QUOTA_EXHAUST:  API Key 配额耗尽
 *
 * 通知渠道：
 * - Email（异步发送）
 * - Webhook（HTTP POST 回调）
 * - 内部告警事件表（持久化记录）
 */
@Service
public class AlertService {

    // TODO: 注入 AlertRuleRepository
    // TODO: 注入 AlertEventRepository

    /**
     * 发送告警
     */
    public Mono<Void> sendAlert(AlertSeverity severity, String message) {
        // TODO: 持久化到 alert_event 表
        // TODO: 匹配告警规则，确定通知渠道和接收人
        // TODO: 异步发送通知（email / webhook）
        return Mono.empty();
    }

    /**
     * 发送带上下文的告警
     */
    public Mono<Void> sendAlert(AlertSeverity severity, String message, Object context) {
        // TODO: 同上，附带 context JSON
        return Mono.empty();
    }

    // TODO: 确认告警 acknowledgeAlert(Long eventId)
    // TODO: 查询未确认告警列表
}
