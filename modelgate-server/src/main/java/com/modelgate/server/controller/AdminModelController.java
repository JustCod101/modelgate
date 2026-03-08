package com.modelgate.server.controller;

import com.modelgate.server.common.Result;
import com.modelgate.server.domain.entity.ModelConfig;
import com.modelgate.server.domain.entity.ModelProvider;
import com.modelgate.server.repository.ModelConfigRepository;
import com.modelgate.server.repository.ModelProviderRepository;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * 模型管理控制器 — /admin/providers, /admin/models
 *
 * 接口列表：
 * - POST   /admin/providers         添加模型提供商
 * - GET    /admin/providers         查询提供商列表
 * - PUT    /admin/providers/{id}    更新提供商配置
 * - POST   /admin/models            添加模型配置
 * - GET    /admin/models            查询模型列表
 * - GET    /admin/models/{id}       查询模型详情
 * - PUT    /admin/models/{id}       更新模型配置
 * - DELETE /admin/models/{id}       停用模型（INACTIVE）
 */
@RestController
@RequestMapping("/admin")
public class AdminModelController {

    private final ModelProviderRepository providerRepository;
    private final ModelConfigRepository modelConfigRepository;

    public AdminModelController(ModelProviderRepository providerRepository,
                                 ModelConfigRepository modelConfigRepository) {
        this.providerRepository = providerRepository;
        this.modelConfigRepository = modelConfigRepository;
    }

    // ==================== 提供商 CRUD ====================

    /** 添加模型提供商 */
    @PostMapping("/providers")
    public Mono<Result<ModelProvider>> createProvider(@RequestBody ModelProvider provider) {
        provider.setStatus("ACTIVE");
        provider.setCreatedAt(Instant.now());
        provider.setUpdatedAt(Instant.now());
        return providerRepository.save(provider)
                .map(Result::ok);
    }

    /** 查询提供商列表 */
    @GetMapping("/providers")
    public Mono<Result<List<ModelProvider>>> listProviders() {
        return providerRepository.findAll()
                .doOnNext(p -> p.setApiKeyEncrypted(null))  // 脱敏
                .collectList()
                .map(Result::ok);
    }

    /** 更新提供商配置 */
    @PutMapping("/providers/{id}")
    public Mono<Result<ModelProvider>> updateProvider(@PathVariable Long id,
                                                       @RequestBody ModelProvider input) {
        return providerRepository.findById(id)
                .flatMap(existing -> {
                    if (input.getName() != null) existing.setName(input.getName());
                    if (input.getDisplayName() != null) existing.setDisplayName(input.getDisplayName());
                    if (input.getBaseUrl() != null) existing.setBaseUrl(input.getBaseUrl());
                    if (input.getApiKeyEncrypted() != null) existing.setApiKeyEncrypted(input.getApiKeyEncrypted());
                    if (input.getProtocolType() != null) existing.setProtocolType(input.getProtocolType());
                    if (input.getHealthCheckUrl() != null) existing.setHealthCheckUrl(input.getHealthCheckUrl());
                    if (input.getStatus() != null) existing.setStatus(input.getStatus());
                    if (input.getConfig() != null) existing.setConfig(input.getConfig());
                    existing.setUpdatedAt(Instant.now());
                    return providerRepository.save(existing);
                })
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "提供商不存在"));
    }

    // ==================== 模型配置 CRUD ====================

    /** 添加模型配置 */
    @PostMapping("/models")
    public Mono<Result<ModelConfig>> createModel(@RequestBody ModelConfig model) {
        // 校验提供商是否存在
        return providerRepository.findById(model.getProviderId())
                .flatMap(provider -> {
                    model.setStatus("ACTIVE");
                    model.setCreatedAt(Instant.now());
                    model.setUpdatedAt(Instant.now());
                    return modelConfigRepository.save(model);
                })
                .map(Result::ok)
                .defaultIfEmpty(Result.error(400, "提供商不存在: " + model.getProviderId()));
    }

    /** 查询模型列表 */
    @GetMapping("/models")
    public Mono<Result<List<ModelConfig>>> listModels() {
        return modelConfigRepository.findAll()
                .collectList()
                .map(Result::ok);
    }

    /** 查询模型详情 */
    @GetMapping("/models/{id}")
    public Mono<Result<ModelConfig>> getModel(@PathVariable Long id) {
        return modelConfigRepository.findById(id)
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "模型不存在"));
    }

    /** 更新模型配置（价格/超时/权重/熔断参数等） */
    @PutMapping("/models/{id}")
    public Mono<Result<ModelConfig>> updateModel(@PathVariable Long id,
                                                   @RequestBody ModelConfig input) {
        return modelConfigRepository.findById(id)
                .flatMap(existing -> {
                    if (input.getModelName() != null) existing.setModelName(input.getModelName());
                    if (input.getUpstreamModel() != null) existing.setUpstreamModel(input.getUpstreamModel());
                    if (input.getModelType() != null) existing.setModelType(input.getModelType());
                    if (input.getInputPricePerMtok() != null) existing.setInputPricePerMtok(input.getInputPricePerMtok());
                    if (input.getOutputPricePerMtok() != null) existing.setOutputPricePerMtok(input.getOutputPricePerMtok());
                    if (input.getMaxContextLength() != null) existing.setMaxContextLength(input.getMaxContextLength());
                    if (input.getMaxOutputTokens() != null) existing.setMaxOutputTokens(input.getMaxOutputTokens());
                    if (input.getDefaultTimeoutMs() != null) existing.setDefaultTimeoutMs(input.getDefaultTimeoutMs());
                    if (input.getMaxConcurrent() != null) existing.setMaxConcurrent(input.getMaxConcurrent());
                    if (input.getWeight() != null) existing.setWeight(input.getWeight());
                    if (input.getPriority() != null) existing.setPriority(input.getPriority());
                    if (input.getTags() != null) existing.setTags(input.getTags());
                    if (input.getCircuitBreakerEnabled() != null) existing.setCircuitBreakerEnabled(input.getCircuitBreakerEnabled());
                    if (input.getFailureRateThreshold() != null) existing.setFailureRateThreshold(input.getFailureRateThreshold());
                    if (input.getSlowCallThresholdMs() != null) existing.setSlowCallThresholdMs(input.getSlowCallThresholdMs());
                    if (input.getStatus() != null) existing.setStatus(input.getStatus());
                    existing.setUpdatedAt(Instant.now());
                    return modelConfigRepository.save(existing);
                })
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "模型不存在"));
    }

    /** 停用模型（状态改为 INACTIVE） */
    @DeleteMapping("/models/{id}")
    public Mono<Result<String>> deactivateModel(@PathVariable Long id) {
        return modelConfigRepository.findById(id)
                .flatMap(model -> {
                    model.setStatus("INACTIVE");
                    model.setUpdatedAt(Instant.now());
                    return modelConfigRepository.save(model);
                })
                .map(m -> Result.ok("模型已停用"))
                .defaultIfEmpty(Result.error(404, "模型不存在"));
    }
}
