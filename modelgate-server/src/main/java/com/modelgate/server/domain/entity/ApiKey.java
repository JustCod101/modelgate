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

    // TODO: getter/setter 或引入 Lombok
}
