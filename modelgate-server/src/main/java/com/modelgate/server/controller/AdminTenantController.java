package com.modelgate.server.controller;

import com.modelgate.server.common.Result;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    // TODO: 注入 TenantRepository, ApiKeyRepository, UsageDailyRepository

    // TODO: POST   / — 创建租户
    // TODO: GET    / — 查询租户列表（分页）
    // TODO: GET    /{id} — 查询租户详情
    // TODO: PUT    /{id} — 更新租户（名称/预算/状态）
    // TODO: POST   /{id}/keys — 创建 API Key（生成随机 key，存储 SHA-256 哈希）
    // TODO: GET    /{id}/keys — 查看 API Key 列表（脱敏显示，只露前缀）
    // TODO: DELETE /{id}/keys/{keyId} — 吊销 API Key（状态改为 REVOKED）
    // TODO: GET    /{id}/usage — 查看用量统计（按日期范围、模型维度聚合）
}
