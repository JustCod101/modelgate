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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getMonthlyBudgetCents() { return monthlyBudgetCents; }
    public void setMonthlyBudgetCents(Long monthlyBudgetCents) { this.monthlyBudgetCents = monthlyBudgetCents; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
