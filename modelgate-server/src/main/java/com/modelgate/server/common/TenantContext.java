package com.modelgate.server.common;

import java.time.Instant;
import java.util.List;

/**
 * 租户上下文 — 在网关过滤器链中传递的认证信息
 *
 * 由 AuthGatewayFilter 从 Redis / DB 加载后注入到 ServerWebExchange 属性中，
 * 后续过滤器通过 exchange.getAttribute("X-Tenant-Context") 获取。
 */
public class TenantContext {

    public static final String ATTRIBUTE_KEY = "X-Tenant-Context";

    private Long tenantId;
    private String tenantName;
    private String tenantStatus;
    private Long apiKeyId;
    private String keyStatus;
    private Instant expiresAt;

    /** 该 Key 的权限列表：chat / embedding / image / admin */
    private List<String> permissions;

    /** 该 Key 允许的模型列表，null 表示全部 */
    private List<String> allowedModels;

    // ---- 限流配置 ----
    private Integer rateLimitRpm;
    private Integer rateLimitTpm;
    /** 单 Key 的 RPM 限制 */
    private Integer keyRateLimitRpm;

    /**
     * 判断是否允许调用指定模型
     *
     * @param model 请求的模型名
     * @return allowedModels 为 null 或空列表时不限制；否则检查白名单
     */
    public boolean isModelAllowed(String model) {
        if (allowedModels == null || allowedModels.isEmpty()) {
            return true;
        }
        return allowedModels.contains(model);
    }

    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }

    public String getTenantName() { return tenantName; }
    public void setTenantName(String tenantName) { this.tenantName = tenantName; }

    public String getTenantStatus() { return tenantStatus; }
    public void setTenantStatus(String tenantStatus) { this.tenantStatus = tenantStatus; }

    public Long getApiKeyId() { return apiKeyId; }
    public void setApiKeyId(Long apiKeyId) { this.apiKeyId = apiKeyId; }

    public String getKeyStatus() { return keyStatus; }
    public void setKeyStatus(String keyStatus) { this.keyStatus = keyStatus; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public List<String> getPermissions() { return permissions; }
    public void setPermissions(List<String> permissions) { this.permissions = permissions; }

    public List<String> getAllowedModels() { return allowedModels; }
    public void setAllowedModels(List<String> allowedModels) { this.allowedModels = allowedModels; }

    public Integer getRateLimitRpm() { return rateLimitRpm; }
    public void setRateLimitRpm(Integer rateLimitRpm) { this.rateLimitRpm = rateLimitRpm; }

    public Integer getRateLimitTpm() { return rateLimitTpm; }
    public void setRateLimitTpm(Integer rateLimitTpm) { this.rateLimitTpm = rateLimitTpm; }

    public Integer getKeyRateLimitRpm() { return keyRateLimitRpm; }
    public void setKeyRateLimitRpm(Integer keyRateLimitRpm) { this.keyRateLimitRpm = keyRateLimitRpm; }
}
