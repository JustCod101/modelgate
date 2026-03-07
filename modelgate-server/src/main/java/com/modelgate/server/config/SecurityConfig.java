package com.modelgate.server.config;

import org.springframework.context.annotation.Configuration;

/**
 * 安全配置
 *
 * 管理 API 认证策略：
 * - /v1/** 公开 API：通过 AuthGatewayFilter 的 API Key 认证
 * - /admin/** 管理 API：需要 admin 权限的 API Key
 * - /actuator/** 运维端点：IP 白名单或内部访问
 */
@Configuration
public class SecurityConfig {

    // TODO: 配置 WebFlux Security（如果需要）
    // TODO: 配置 CORS 策略
    // TODO: 配置 actuator 端点访问控制
}
