package com.modelgate.server.controller;

import com.modelgate.server.common.Result;
import com.modelgate.server.domain.vo.ModelHealthVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 健康状态控制器 — /admin/health
 *
 * 提供各模型的实时健康状态和熔断器状态查询
 */
@RestController
@RequestMapping("/admin/health")
public class HealthController {

    // TODO: 注入 ModelHealthService
    // TODO: 注入 CircuitBreakerService
    // TODO: 注入 ModelConfigRepository

    /**
     * 查询所有模型的健康状态
     */
    @GetMapping
    public Mono<Result<List<ModelHealthVO>>> getAllModelHealth() {
        // TODO: 查询所有活跃模型
        // TODO: 逐个查询健康状态和熔断器状态
        // TODO: 组装 ModelHealthVO 列表返回
        return Mono.just(Result.ok(List.of()));
    }
}
