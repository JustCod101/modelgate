package com.modelgate.server.config;

import org.springframework.context.annotation.Configuration;

/**
 * Redis 响应式客户端配置
 *
 * 用途：限流令牌桶、API Key 缓存、模型健康状态、实时用量计数器
 */
@Configuration
public class RedisConfig {

    // TODO: 配置 ReactiveRedisTemplate 序列化（StringRedisSerializer）
    // TODO: 配置 Redis Lua 脚本（令牌桶限流）
}
