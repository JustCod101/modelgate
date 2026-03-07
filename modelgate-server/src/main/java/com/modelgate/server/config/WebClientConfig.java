package com.modelgate.server.config;

import org.springframework.context.annotation.Configuration;

/**
 * WebClient (Reactor Netty) HTTP 客户端配置
 *
 * 用于向上游模型提供商发起非阻塞请求，支持 SSE 流式响应
 */
@Configuration
public class WebClientConfig {

    // TODO: 配置 WebClient.Builder Bean
    // TODO: 设置连接超时、读取超时
    // TODO: 配置连接池大小（maxConnections, pendingAcquireMaxCount）
    // TODO: 配置请求/响应日志拦截器（DEBUG 级别）
}
