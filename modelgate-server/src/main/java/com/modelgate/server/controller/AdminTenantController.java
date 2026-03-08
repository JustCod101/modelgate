package com.modelgate.server.controller;

import com.modelgate.server.common.CryptoUtils;
import com.modelgate.server.common.Result;
import com.modelgate.server.domain.entity.ApiKey;
import com.modelgate.server.domain.entity.Tenant;
import com.modelgate.server.domain.entity.UsageDaily;
import com.modelgate.server.domain.vo.UsageStatVO;
import com.modelgate.server.repository.ApiKeyRepository;
import com.modelgate.server.repository.TenantRepository;
import com.modelgate.server.repository.UsageDailyRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 租户管理控制器 — /admin/tenants
 *
 * 接口列表：
 * - POST   /admin/tenants           创建租户
 * - GET    /admin/tenants           查询租户列表
 * - GET    /admin/tenants/{id}      查询租户详情
 * - PUT    /admin/tenants/{id}      更新租户信息
 * - POST   /admin/tenants/{id}/keys 为租户创建 API Key
 * - GET    /admin/tenants/{id}/keys 查看租户的 API Key 列表
 * - DELETE /admin/tenants/{id}/keys/{keyId} 吊销 API Key
 * - GET    /admin/tenants/{id}/usage 查看租户用量统计
 */
@RestController
@RequestMapping("/admin/tenants")
public class AdminTenantController {

    private final TenantRepository tenantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final UsageDailyRepository usageDailyRepository;

    public AdminTenantController(TenantRepository tenantRepository,
                                  ApiKeyRepository apiKeyRepository,
                                  UsageDailyRepository usageDailyRepository) {
        this.tenantRepository = tenantRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.usageDailyRepository = usageDailyRepository;
    }

    // ==================== 租户 CRUD ====================

    /** 创建租户 */
    @PostMapping
    public Mono<Result<Tenant>> create(@RequestBody Tenant tenant) {
        tenant.setStatus("ACTIVE");
        tenant.setCreatedAt(Instant.now());
        tenant.setUpdatedAt(Instant.now());
        return tenantRepository.save(tenant)
                .map(Result::ok);
    }

    /** 查询租户列表 */
    @GetMapping
    public Mono<Result<List<Tenant>>> list() {
        return tenantRepository.findAll()
                .collectList()
                .map(Result::ok);
    }

    /** 查询租户详情 */
    @GetMapping("/{id}")
    public Mono<Result<Tenant>> getById(@PathVariable Long id) {
        return tenantRepository.findById(id)
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "租户不存在"));
    }

    /** 更新租户信息 */
    @PutMapping("/{id}")
    public Mono<Result<Tenant>> update(@PathVariable Long id, @RequestBody Tenant input) {
        return tenantRepository.findById(id)
                .flatMap(existing -> {
                    if (input.getName() != null) existing.setName(input.getName());
                    if (input.getDescription() != null) existing.setDescription(input.getDescription());
                    if (input.getContactEmail() != null) existing.setContactEmail(input.getContactEmail());
                    if (input.getStatus() != null) existing.setStatus(input.getStatus());
                    if (input.getMonthlyBudgetCents() != null) existing.setMonthlyBudgetCents(input.getMonthlyBudgetCents());
                    existing.setUpdatedAt(Instant.now());
                    return tenantRepository.save(existing);
                })
                .map(Result::ok)
                .defaultIfEmpty(Result.error(404, "租户不存在"));
    }

    // ==================== API Key 管理 ====================

    /**
     * 为租户创建 API Key
     *
     * 生成随机 Key，仅在创建时返回明文（后续无法再查看）
     * 数据库存储 SHA-256 哈希值
     */
    @PostMapping("/{id}/keys")
    public Mono<Result<Map<String, Object>>> createApiKey(@PathVariable Long id,
                                                           @RequestBody ApiKey input) {
        return tenantRepository.findById(id)
                .flatMap(tenant -> {
                    // 生成随机 API Key：mg-<uuid>
                    String rawKey = "mg-" + UUID.randomUUID().toString().replace("-", "");
                    String keyPrefix = rawKey.substring(0, 7) + "...";
                    String keyHash = CryptoUtils.sha256(rawKey);

                    ApiKey apiKey = new ApiKey();
                    apiKey.setTenantId(id);
                    apiKey.setKeyHash(keyHash);
                    apiKey.setKeyPrefix(keyPrefix);
                    apiKey.setName(input.getName());
                    apiKey.setPermissions(input.getPermissions());
                    apiKey.setRateLimitRpm(input.getRateLimitRpm());
                    apiKey.setRateLimitTpm(input.getRateLimitTpm());
                    apiKey.setAllowedModels(input.getAllowedModels());
                    apiKey.setStatus("ACTIVE");
                    apiKey.setExpiresAt(input.getExpiresAt());
                    apiKey.setCreatedAt(Instant.now());

                    return apiKeyRepository.save(apiKey)
                            .map(saved -> Result.ok(Map.<String, Object>of(
                                    "id", saved.getId(),
                                    "key", rawKey,          // 仅此一次返回明文
                                    "keyPrefix", keyPrefix,
                                    "name", saved.getName() != null ? saved.getName() : ""
                            )));
                })
                .defaultIfEmpty(Result.error(404, "租户不存在"));
    }

    /**
     * 查看租户的 API Key 列表（脱敏显示，只露前缀）
     */
    @GetMapping("/{id}/keys")
    public Mono<Result<List<ApiKey>>> listApiKeys(@PathVariable Long id) {
        return apiKeyRepository.findByTenantId(id)
                .doOnNext(key -> key.setKeyHash(null))   // 脱敏：隐藏哈希值
                .collectList()
                .map(Result::ok);
    }

    /**
     * 吊销 API Key
     */
    @DeleteMapping("/{id}/keys/{keyId}")
    public Mono<Result<String>> revokeApiKey(@PathVariable Long id,
                                              @PathVariable Long keyId) {
        return apiKeyRepository.findById(keyId)
                .filter(key -> key.getTenantId().equals(id))
                .flatMap(key -> {
                    key.setStatus("REVOKED");
                    return apiKeyRepository.save(key);
                })
                .map(key -> Result.ok("API Key 已吊销"))
                .defaultIfEmpty(Result.error(404, "API Key 不存在"));
    }

    // ==================== 用量查询 ====================

    /**
     * 查看租户用量统计（按日期范围）
     */
    @GetMapping("/{id}/usage")
    public Mono<Result<List<UsageStatVO>>> tenantUsage(
            @PathVariable Long id,
            @RequestParam(defaultValue = "#{T(java.time.LocalDate).now().minusDays(7)}")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(defaultValue = "#{T(java.time.LocalDate).now()}")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {

        if (from == null) from = LocalDate.now().minusDays(7);
        if (to == null) to = LocalDate.now();

        return usageDailyRepository.findByTenantIdAndDateBetween(id, from, to)
                .map(this::toUsageStatVO)
                .collectList()
                .map(Result::ok);
    }

    private UsageStatVO toUsageStatVO(UsageDaily daily) {
        UsageStatVO vo = new UsageStatVO();
        vo.setModelName(daily.getModelName());
        vo.setDate(daily.getDate() != null ? daily.getDate().toString() : null);
        vo.setRequestCount(daily.getRequestCount());
        vo.setTotalTokens(daily.getTotalTokens());
        vo.setCostCents(daily.getCostCents());
        vo.setAvgLatencyMs(daily.getAvgLatencyMs());
        vo.setP99LatencyMs(daily.getP99LatencyMs());
        return vo;
    }
}
