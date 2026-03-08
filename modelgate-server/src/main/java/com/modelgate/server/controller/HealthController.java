package com.modelgate.server.controller;

import com.modelgate.server.common.Result;
import com.modelgate.server.domain.vo.ModelHealthVO;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.ModelProviderRepository;
import com.modelgate.server.service.CircuitBreakerService;
import com.modelgate.server.service.ModelHealthService;
import org.springframework.web.bind.annotation.*;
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

    private final ModelHealthService healthService;
    private final CircuitBreakerService circuitBreakerService;
    private final ModelConfigRepository modelConfigRepository;
    private final ModelProviderRepository providerRepository;

    public HealthController(ModelHealthService healthService,
                            CircuitBreakerService circuitBreakerService,
                            ModelConfigRepository modelConfigRepository,
                            ModelProviderRepository providerRepository) {
        this.healthService = healthService;
        this.circuitBreakerService = circuitBreakerService;
        this.modelConfigRepository = modelConfigRepository;
        this.providerRepository = providerRepository;
    }

    /**
     * 查询所有活跃模型的健康状态
     */
    @GetMapping
    public Mono<Result<List<ModelHealthVO>>> getAllModelHealth() {
        return modelConfigRepository.findAllActive()
                .flatMap(model ->
                        healthService.isHealthy(model.getId())
                                .flatMap(healthy ->
                                        providerRepository.findById(model.getProviderId())
                                                .map(provider -> {
                                                    ModelHealthVO vo = new ModelHealthVO();
                                                    vo.setModelId(model.getId());
                                                    vo.setModelName(model.getModelName());
                                                    vo.setProviderName(provider.getDisplayName());
                                                    vo.setHealthy(healthy);
                                                    vo.setCircuitBreakerState(
                                                            circuitBreakerService.getState(model.getId()));
                                                    return vo;
                                                })
                                                .defaultIfEmpty(buildVO(model.getId(), model.getModelName(),
                                                        "未知", healthy))
                                )
                )
                .collectList()
                .map(Result::ok);
    }

    /**
     * 重置指定模型的熔断器
     */
    @PostMapping("/{modelId}/reset-circuit-breaker")
    public Mono<Result<String>> resetCircuitBreaker(@PathVariable Long modelId) {
        circuitBreakerService.reset(modelId);
        return Mono.just(Result.ok("熔断器已重置"));
    }

    private ModelHealthVO buildVO(Long modelId, String modelName,
                                   String providerName, boolean healthy) {
        ModelHealthVO vo = new ModelHealthVO();
        vo.setModelId(modelId);
        vo.setModelName(modelName);
        vo.setProviderName(providerName);
        vo.setHealthy(healthy);
        vo.setCircuitBreakerState(circuitBreakerService.getState(modelId));
        return vo;
    }
}
