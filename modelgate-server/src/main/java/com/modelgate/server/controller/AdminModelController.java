package com.modelgate.server.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模型管理控制器 — /admin/models, /admin/providers
 *
 * 接口列表：
 * - POST   /admin/providers         添加模型提供商
 * - GET    /admin/providers         查询提供商列表
 * - PUT    /admin/providers/{id}    更新提供商配置
 * - POST   /admin/models            添加模型配置
 * - GET    /admin/models            查询模型列表
 * - PUT    /admin/models/{id}       更新模型配置（价格/超时/权重/熔断参数）
 * - DELETE /admin/models/{id}       停用模型（状态改为 INACTIVE）
 */
@RestController
@RequestMapping("/admin")
public class AdminModelController {

    // TODO: 注入 ModelProviderRepository, ModelConfigRepository

    // TODO: 提供商 CRUD
    // TODO: 模型配置 CRUD
    // TODO: 更新模型配置时需同步刷新 SmartRouter 缓存
    // TODO: 停用模型时检查是否有路由规则引用
}
