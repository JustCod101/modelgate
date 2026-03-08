package com.modelgate.server.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * WebClient (Reactor Netty) HTTP 客户端配置
 *
 * 用于向上游模型提供商发起非阻塞请求，支持 SSE 流式响应
 */
@Configuration
public class WebClientConfig {

    @Bean
    public WebClient.Builder webClientBuilder() {
        // 连接池配置
        ConnectionProvider connectionProvider = ConnectionProvider.builder("upstream-pool")
                .maxConnections(200)                        // 最大连接数
                .pendingAcquireMaxCount(500)                // 等待队列最大数
                .pendingAcquireTimeout(Duration.ofSeconds(10))
                .maxIdleTime(Duration.ofSeconds(30))        // 空闲连接超时
                .maxLifeTime(Duration.ofMinutes(5))         // 连接最大存活时间
                .build();

        // Netty HttpClient 配置
        HttpClient httpClient = HttpClient.create(connectionProvider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)     // 连接超时 5s
                .doOnConnected(conn ->
                        conn.addHandlerLast(new ReadTimeoutHandler(120, TimeUnit.SECONDS))  // 读超时 120s（流式响应需要较长时间）
                );

        // 响应体大小限制：16MB（LLM 长文本响应可能较大）
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();

        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .exchangeStrategies(strategies);
    }
}
