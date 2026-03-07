package com.modelgate.server.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 路由规则管理控制器 — /admin/routing-rules
 *
 * 接口列表：
 * - POST   /admin/routing-rules       创建路由规则
 * - GET    /admin/routing-rules       查询规则列表（按优先级排序）
 * - GET    /admin/routing-rules/{id}  查询规则详情
 * - PUT    /admin/routing-rules/{id}  更新规则配置
 * - DELETE /admin/routing-rules/{id}  删除规则
 * - PUT    /admin/routing-rules/{id}/toggle 启用/禁用规则
 */
@RestController
@RequestMapping("/admin/routing-rules")
public class AdminRoutingController {

    // TODO: 注入 RoutingRuleRepository

    // TODO: 路由规则 CRUD
    // TODO: 创建/更新时校验 match_condition 和 route_config JSON 格式
    // TODO: 校验 route_config 中引用的模型 ID 是否存在
    // TODO: 启用/禁用切换
}
