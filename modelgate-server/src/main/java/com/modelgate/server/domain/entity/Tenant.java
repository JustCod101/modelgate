package com.modelgate.server.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 租户实体 — 对应业务线/部门
 */
@Table("tenant")
public class Tenant {

    @Id
    private Long id;

    /** 业务线名称（唯一） */
    private String name;

    private String description;

    private String contactEmail;

    /** 状态：ACTIVE / SUSPENDED / ARCHIVED */
    private String status;

    /** 月预算（单位：分） */
    private Long monthlyBudgetCents;

    private Instant createdAt;

    private Instant updatedAt;

    // TODO: getter/setter 或引入 Lombok
}
