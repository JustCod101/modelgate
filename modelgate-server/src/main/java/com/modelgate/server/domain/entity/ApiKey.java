package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * API Key 实体 — 认证凭证，关联租户
 */
@Table("api_key")
public class ApiKey {

    @Id
    private Long id;

    private Long tenantId;

    /** SHA-256 哈希值（不存储明文） */
    private String keyHash;

    /** 前缀标识，如 "mg-xxxx" */
    private String keyPrefix;

    /** 备注名称 */
    private String name;

    /** 权限列表 JSON: ["chat","embedding","image","admin"] */
    private String permissions;

    /** 每分钟请求数限制 */
    private Integer rateLimitRpm;

    /** 每分钟 Token 数限制 */
    private Integer rateLimitTpm;

    /** 允许调用的模型列表 JSON，null 表示全部 */
    private String allowedModels;

    /** 状态：ACTIVE / REVOKED */
    private String status;

    /** 过期时间 */
    private Instant expiresAt;

    /** 最后使用时间 */
    private Instant lastUsedAt;

    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }

    public String getKeyHash() { return keyHash; }
    public void setKeyHash(String keyHash) { this.keyHash = keyHash; }

    public String getKeyPrefix() { return keyPrefix; }
    public void setKeyPrefix(String keyPrefix) { this.keyPrefix = keyPrefix; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPermissions() { return permissions; }
    public void setPermissions(String permissions) { this.permissions = permissions; }

    public Integer getRateLimitRpm() { return rateLimitRpm; }
    public void setRateLimitRpm(Integer rateLimitRpm) { this.rateLimitRpm = rateLimitRpm; }

    public Integer getRateLimitTpm() { return rateLimitTpm; }
    public void setRateLimitTpm(Integer rateLimitTpm) { this.rateLimitTpm = rateLimitTpm; }

    public String getAllowedModels() { return allowedModels; }
    public void setAllowedModels(String allowedModels) { this.allowedModels = allowedModels; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
