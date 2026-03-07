# 高可用大模型统一 API 网关与调度分发平台 — 完整解决方案设计

## 一、项目概述

**项目名称：** ModelGate — 企业级大模型统一 API 网关与智能调度平台  
**技术定位：** 基于 SpringBoot + Spring Cloud Gateway 构建的高可用 LLM 接入中间件  
**核心价值：** 解决企业多业务线接入多种大模型时面临的接口碎片化、Token 成本失控、并发洪峰冲垮模型服务三大痛点

---

## 二、项目背景与问题分析

### 2.1 企业痛点

```
痛点一：接口碎片化
┌─────────┐     ┌───────────────┐
│ 业务线 A │────→│ OpenAI API    │  每个业务线自己对接
│ 业务线 B │────→│ 通义千问 API  │  接口格式不统一
│ 业务线 C │────→│ 文心一言 API  │  秘钥散落各处
│ 业务线 D │────→│ 本地 vLLM     │  无法统一管控
└─────────┘     └───────────────┘

痛点二：成本不可控
- 无统一的 Token 用量统计
- 无法按业务线/部门分配配额
- 高成本模型(GPT-4o)被滥用调用
- 月底账单惊吓

痛点三：稳定性差
- 单一模型服务宕机 → 所有业务不可用
- 突发流量无限流 → 模型服务被打挂
- 无超时/重试/降级策略
- 无法监控各模型的健康状态
```

### 2.2 ModelGate 解决方案

```
                                ModelGate 统一网关
┌─────────┐     ┌──────────────────────────────────────────┐     ┌───────────┐
│ 业务线 A │     │                                          │     │ OpenAI    │
│ 业务线 B │────→│  统一API ─→ 认证 ─→ 限流 ─→ 路由 ─→ 调度 │────→│ 通义千问  │
│ 业务线 C │     │       │                        │         │     │ 文心一言  │
│ 业务线 D │     │   Token计量  日志审计  熔断降级  负载均衡  │     │ 本地vLLM  │
└─────────┘     └──────────────────────────────────────────┘     └───────────┘
                     │         │         │          │
                  配额管理  成本看板  健康检查   告警通知
```

---

## 三、整体架构设计

### 3.1 分层架构

```
┌──────────────────────────────────────────────────────────────────────┐
│                         接入层 Access Layer                          │
│  统一 REST API (/v1/chat/completions)                                │
│  OpenAI 兼容协议 · API Key 认证 · 请求签名校验                        │
├──────────────────────────────────────────────────────────────────────┤
│                     网关层 Gateway Layer                              │
│  Spring Cloud Gateway                                                │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐  │
│  │ 认证过滤器│ │ 限流过滤器│ │ 计量过滤器│ │ 路由过滤器│ │ 日志过滤器│  │
│  │AuthFilter│ │RateLimit │ │Metering  │ │Router    │ │AuditLog  │  │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘ └──────────┘  │
├──────────────────────────────────────────────────────────────────────┤
│                     调度层 Dispatch Layer                             │
│  ┌────────────────┐ ┌──────────────┐ ┌────────────────────────────┐ │
│  │ 智能路由引擎    │ │ 负载均衡器    │ │ 容错引擎                    │ │
│  │                │ │              │ │                            │ │
│  │ ·成本优先策略  │ │ ·加权轮询    │ │ ·超时控制(per-model)       │ │
│  │ ·质量优先策略  │ │ ·最少连接    │ │ ·自动重试(指数退避)        │ │
│  │ ·混合策略     │ │ ·一致性哈希  │ │ ·熔断降级(Resilience4j)    │ │
│  │ ·A/B 灰度     │ │ ·健康感知    │ │ ·Fallback 备选模型         │ │
│  └────────────────┘ └──────────────┘ └────────────────────────────┘ │
├──────────────────────────────────────────────────────────────────────┤
│                     适配层 Adapter Layer                              │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐  │
│  │ OpenAI   │ │ 通义千问  │ │ 文心一言  │ │ vLLM     │ │ Ollama   │  │
│  │ Adapter  │ │ Adapter  │ │ Adapter  │ │ Adapter  │ │ Adapter  │  │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘ └──────────┘  │
├──────────────────────────────────────────────────────────────────────┤
│                     数据层 Data Layer                                 │
│  PostgreSQL(配置/用量/审计) · Redis(限流/缓存/会话) · Prometheus(监控) │
└──────────────────────────────────────────────────────────────────────┘
```

### 3.2 核心技术栈

| 层级 | 技术选型 | 用途 |
|------|---------|------|
| 核心框架 | SpringBoot 3.2 + JDK 17 | 服务基座 |
| API 网关 | Spring Cloud Gateway (WebFlux) | 响应式网关，非阻塞 I/O |
| 服务治理 | Resilience4j | 熔断、限流、重试、舱壁隔离 |
| 限流 | Redis + Lua 脚本 (令牌桶) | 多维度分布式限流 |
| 关系数据库 | PostgreSQL 16 | 配置管理、用量统计、审计日志 |
| 缓存 | Redis 7 | 令牌桶计数、API Key 缓存、语义缓存 |
| HTTP 客户端 | WebClient (Reactor Netty) | 非阻塞模型调用，支持 SSE 流式 |
| 流式传输 | SSE (Server-Sent Events) | 大模型流式响应透传 |
| 监控 | Micrometer + Prometheus + Grafana | 全链路指标采集与可视化 |
| 认证 | API Key + HMAC 签名 | 无状态认证，支持多租户 |
| 容器化 | Docker + Docker Compose | 全栈一键部署 |
| API 文档 | SpringDoc OpenAPI 3 | 自动生成 Swagger 文档 |

---

## 四、数据库建模（重点展示）

### 4.1 完整 Schema 设计

```sql
-- ============================================================
-- ModelGate 数据库 Schema
-- ============================================================

-- ============================================================
-- 1. 租户与 API Key 管理
-- ============================================================

CREATE TABLE tenant (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128) NOT NULL UNIQUE,    -- 业务线/部门名称
    description     TEXT,
    contact_email   VARCHAR(128),
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    -- ACTIVE / SUSPENDED / ARCHIVED
    monthly_budget_cents BIGINT DEFAULT 0,           -- 月预算(分)
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE api_key (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT NOT NULL REFERENCES tenant(id),
    key_hash        VARCHAR(64) NOT NULL UNIQUE,     -- SHA-256(api_key)
    key_prefix      VARCHAR(8) NOT NULL,             -- 前缀用于识别 "mg-xxxx"
    name            VARCHAR(128),                    -- 备注名称
    permissions     JSONB NOT NULL DEFAULT '["chat"]',
    -- ["chat", "embedding", "image", "admin"]
    rate_limit_rpm  INT DEFAULT 60,                  -- 每分钟请求数限制
    rate_limit_tpm  INT DEFAULT 100000,              -- 每分钟 Token 数限制
    allowed_models  JSONB,                           -- 允许调用的模型列表, null=全部
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    expires_at      TIMESTAMPTZ,                     -- 过期时间
    last_used_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_apikey_hash ON api_key(key_hash);
CREATE INDEX idx_apikey_tenant ON api_key(tenant_id);

-- ============================================================
-- 2. 模型提供商与模型配置
-- ============================================================

CREATE TABLE model_provider (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(64) NOT NULL UNIQUE,      -- openai, dashscope, qianfan, local-vllm
    display_name    VARCHAR(128) NOT NULL,
    base_url        VARCHAR(512) NOT NULL,
    api_key_encrypted VARCHAR(512),                   -- AES 加密存储
    protocol_type   VARCHAR(32) NOT NULL DEFAULT 'OPENAI_COMPATIBLE',
    -- OPENAI_COMPATIBLE / DASHSCOPE / QIANFAN / CUSTOM
    health_check_url VARCHAR(512),                    -- 健康检查端点
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    config          JSONB,                            -- 额外配置
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE model_config (
    id              BIGSERIAL PRIMARY KEY,
    provider_id     BIGINT NOT NULL REFERENCES model_provider(id),
    model_name      VARCHAR(128) NOT NULL,            -- 对外暴露的模型名
    upstream_model  VARCHAR(128) NOT NULL,            -- 上游实际模型名
    model_type      VARCHAR(32) NOT NULL DEFAULT 'CHAT',
    -- CHAT / EMBEDDING / IMAGE / AUDIO
    
    -- 成本配置（每百万 Token, 单位：分）
    input_price_per_mtok   INT NOT NULL DEFAULT 0,    -- 输入价格
    output_price_per_mtok  INT NOT NULL DEFAULT 0,    -- 输出价格
    
    -- 性能配置
    max_context_length  INT DEFAULT 128000,
    max_output_tokens   INT DEFAULT 4096,
    default_timeout_ms  INT DEFAULT 60000,            -- 默认超时
    max_concurrent      INT DEFAULT 50,               -- 最大并发
    
    -- 路由权重
    weight          INT NOT NULL DEFAULT 100,          -- 负载均衡权重
    priority        INT NOT NULL DEFAULT 0,            -- 路由优先级 (0最高)
    tags            JSONB DEFAULT '[]',                -- 标签: ["fast","cheap","quality"]
    
    -- 熔断配置
    circuit_breaker_enabled BOOLEAN DEFAULT TRUE,
    failure_rate_threshold  FLOAT DEFAULT 0.5,         -- 50% 失败率触发熔断
    slow_call_threshold_ms  INT DEFAULT 30000,         -- 慢调用阈值
    
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_model_provider ON model_config(provider_id);
CREATE INDEX idx_model_name ON model_config(model_name);
CREATE INDEX idx_model_type ON model_config(model_type);

-- ============================================================
-- 3. 路由规则配置
-- ============================================================

CREATE TABLE routing_rule (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128) NOT NULL,
    description     TEXT,
    rule_type       VARCHAR(32) NOT NULL,
    -- MODEL_ALIAS: 模型别名映射
    -- COST_OPTIMIZED: 成本优先路由
    -- QUALITY_FIRST: 质量优先路由
    -- AB_TEST: A/B 测试灰度
    -- FALLBACK_CHAIN: 降级链路
    
    match_condition JSONB NOT NULL,
    -- 匹配条件: {"tenant_ids": [1,2], "model_pattern": "gpt-*", "tags": ["internal"]}
    
    route_config    JSONB NOT NULL,
    -- 路由配置，根据 rule_type 不同:
    -- MODEL_ALIAS:    {"target_model_id": 5}
    -- COST_OPTIMIZED: {"candidates": [3,5,7], "strategy": "cheapest"}
    -- AB_TEST:        {"variants": [{"model_id":3,"weight":70},{"model_id":5,"weight":30}]}
    -- FALLBACK_CHAIN: {"chain": [3, 5, 7], "timeout_ms": 10000}
    
    priority        INT NOT NULL DEFAULT 0,            -- 规则优先级
    enabled         BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_rule_priority ON routing_rule(priority, enabled);

-- ============================================================
-- 4. 请求日志与 Token 计量（核心表，数据量最大）
-- ============================================================

CREATE TABLE request_log (
    id              BIGSERIAL PRIMARY KEY,
    request_id      VARCHAR(36) NOT NULL UNIQUE,       -- UUID
    tenant_id       BIGINT NOT NULL,
    api_key_id      BIGINT NOT NULL,
    
    -- 请求信息
    requested_model VARCHAR(128) NOT NULL,              -- 用户请求的模型名
    actual_model_id BIGINT,                             -- 实际路由到的模型
    actual_provider VARCHAR(64),
    
    -- Token 计量
    prompt_tokens   INT DEFAULT 0,
    completion_tokens INT DEFAULT 0,
    total_tokens    INT DEFAULT 0,
    
    -- 成本（分）
    cost_cents      INT DEFAULT 0,
    
    -- 性能指标
    ttft_ms         INT,                                -- Time to First Token
    total_latency_ms INT,                               -- 端到端延迟
    upstream_latency_ms INT,                            -- 上游模型延迟
    
    -- 状态
    status_code     INT NOT NULL,                       -- HTTP 状态码
    error_type      VARCHAR(64),                        -- 错误类型
    error_message   TEXT,
    
    -- 路由信息
    routing_rule_id BIGINT,
    retry_count     INT DEFAULT 0,
    is_fallback     BOOLEAN DEFAULT FALSE,
    is_cached       BOOLEAN DEFAULT FALSE,
    
    -- 流式标记
    is_stream       BOOLEAN DEFAULT FALSE,
    
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
    
) PARTITION BY RANGE (created_at);

-- 按月分区（高效清理历史数据）
CREATE TABLE request_log_2025_01 PARTITION OF request_log
    FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');
CREATE TABLE request_log_2025_02 PARTITION OF request_log
    FOR VALUES FROM ('2025-02-01') TO ('2025-03-01');
-- ... 自动建分区脚本

-- 查询索引
CREATE INDEX idx_log_tenant_time ON request_log(tenant_id, created_at DESC);
CREATE INDEX idx_log_model_time ON request_log(requested_model, created_at DESC);
CREATE INDEX idx_log_request_id ON request_log(request_id);

-- ============================================================
-- 5. Token 用量汇总（预聚合表，避免实时 COUNT）
-- ============================================================

CREATE TABLE usage_daily (
    id              BIGSERIAL PRIMARY KEY,
    tenant_id       BIGINT NOT NULL,
    api_key_id      BIGINT,
    model_name      VARCHAR(128) NOT NULL,
    date            DATE NOT NULL,
    
    request_count   INT NOT NULL DEFAULT 0,
    success_count   INT NOT NULL DEFAULT 0,
    error_count     INT NOT NULL DEFAULT 0,
    
    prompt_tokens   BIGINT NOT NULL DEFAULT 0,
    completion_tokens BIGINT NOT NULL DEFAULT 0,
    total_tokens    BIGINT NOT NULL DEFAULT 0,
    cost_cents      BIGINT NOT NULL DEFAULT 0,
    
    avg_latency_ms  INT DEFAULT 0,
    p99_latency_ms  INT DEFAULT 0,
    
    UNIQUE(tenant_id, api_key_id, model_name, date)
);

CREATE INDEX idx_usage_tenant_date ON usage_daily(tenant_id, date DESC);

-- ============================================================
-- 6. 模型健康状态
-- ============================================================

CREATE TABLE model_health (
    id              BIGSERIAL PRIMARY KEY,
    model_config_id BIGINT NOT NULL REFERENCES model_config(id),
    check_time      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    is_healthy      BOOLEAN NOT NULL,
    latency_ms      INT,
    error_message   TEXT,
    consecutive_failures INT DEFAULT 0
);

CREATE INDEX idx_health_model ON model_health(model_config_id, check_time DESC);

-- ============================================================
-- 7. 告警规则与告警记录
-- ============================================================

CREATE TABLE alert_rule (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(128) NOT NULL,
    rule_type       VARCHAR(32) NOT NULL,
    -- BUDGET_EXCEED / ERROR_RATE / LATENCY_SPIKE / MODEL_DOWN / QUOTA_EXHAUST
    condition       JSONB NOT NULL,
    -- {"threshold": 80, "window_minutes": 5, "tenant_id": null}
    notification    JSONB NOT NULL,
    -- {"channels": ["email","webhook"], "recipients": ["admin@company.com"]}
    enabled         BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE alert_event (
    id              BIGSERIAL PRIMARY KEY,
    rule_id         BIGINT REFERENCES alert_rule(id),
    severity        VARCHAR(16) NOT NULL,              -- INFO / WARNING / CRITICAL
    message         TEXT NOT NULL,
    context         JSONB,
    acknowledged    BOOLEAN DEFAULT FALSE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### 4.2 SQL 性能优化策略

| 优化点 | 具体措施 | 效果 |
|-------|---------|------|
| 分区表 | request_log 按月 RANGE 分区 | 亿级日志查询 < 200ms |
| 预聚合 | usage_daily 每日定时汇总 | 用量统计避免全表 COUNT |
| API Key 缓存 | Redis 缓存 key_hash → tenant 映射 | 认证延迟 < 1ms |
| 索引策略 | 复合索引 (tenant_id, created_at DESC) | 按租户查最新日志 |
| 批量写入 | request_log 异步批量 INSERT (100条/批) | 写入吞吐 10x |
| 连接池 | HikariCP min=10, max=50 | 避免连接耗尽 |

---

## 五、核心模块详细设计

### 5.1 认证过滤器 (AuthFilter)

```java
/**
 * API Key 认证过滤器
 * 
 * 认证流程:
 * 1. 从 Header 提取 API Key: Authorization: Bearer mg-xxxxxxxxxxxx
 * 2. SHA-256 哈希后查 Redis 缓存 / PostgreSQL
 * 3. 校验 Key 状态、过期时间、权限
 * 4. 注入租户上下文到请求属性
 */
@Component
public class AuthGatewayFilter implements GlobalFilter, Ordered {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String TENANT_ATTR = "X-Tenant-Context";

    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;
    @Autowired
    private ApiKeyRepository apiKeyRepository;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String authHeader = exchange.getRequest().getHeaders().getFirst(AUTH_HEADER);
        
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return unauthorized(exchange, "Missing or invalid Authorization header");
        }
        
        String apiKey = authHeader.substring(BEARER_PREFIX.length());
        String keyHash = sha256(apiKey);
        
        // 先查 Redis 缓存
        return redisTemplate.opsForValue()
            .get("auth:key:" + keyHash)
            .switchIfEmpty(loadFromDbAndCache(keyHash))
            .flatMap(tenantJson -> {
                TenantContext ctx = parseContext(tenantJson);
                
                // 校验状态
                if (!"ACTIVE".equals(ctx.getKeyStatus())) {
                    return unauthorized(exchange, "API key is " + ctx.getKeyStatus());
                }
                
                // 校验过期
                if (ctx.getExpiresAt() != null && Instant.now().isAfter(ctx.getExpiresAt())) {
                    return unauthorized(exchange, "API key expired");
                }
                
                // 校验模型权限
                String requestedModel = extractRequestedModel(exchange);
                if (!ctx.isModelAllowed(requestedModel)) {
                    return forbidden(exchange, "Model not allowed: " + requestedModel);
                }
                
                // 注入租户上下文
                exchange.getAttributes().put(TENANT_ATTR, ctx);
                
                // 更新最后使用时间（异步，不阻塞请求）
                apiKeyRepository.updateLastUsed(ctx.getApiKeyId())
                    .subscribeOn(Schedulers.boundedElastic())
                    .subscribe();
                
                return chain.filter(exchange);
            });
    }

    @Override
    public int getOrder() {
        return -100;  // 最先执行
    }
    
    private Mono<String> loadFromDbAndCache(String keyHash) {
        return apiKeyRepository.findByKeyHash(keyHash)
            .map(this::toJson)
            .flatMap(json -> redisTemplate.opsForValue()
                .set("auth:key:" + keyHash, json, Duration.ofMinutes(30))
                .thenReturn(json));
    }
}
```

### 5.2 多维度分布式限流 (RateLimiter)

```java
/**
 * 多维度令牌桶限流
 * 
 * 限流维度:
 * L1: 全局限流 — 保护网关自身 (总 QPS 上限)
 * L2: 租户限流 — 按 tenant_id 限流 (RPM + TPM)
 * L3: API Key 限流 — 按单个 Key 限流
 * L4: 模型限流 — 保护上游模型 (最大并发数)
 */
@Component
public class RateLimitGatewayFilter implements GlobalFilter, Ordered {

    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;
    
    // Redis Lua 令牌桶脚本（原子操作）
    private static final String TOKEN_BUCKET_SCRIPT = """
        local key = KEYS[1]
        local capacity = tonumber(ARGV[1])
        local refill_rate = tonumber(ARGV[2])
        local now = tonumber(ARGV[3])
        local requested = tonumber(ARGV[4])
        
        local bucket = redis.call('hmget', key, 'tokens', 'last_refill')
        local tokens = tonumber(bucket[1]) or capacity
        local last_refill = tonumber(bucket[2]) or now
        
        -- 补充令牌
        local elapsed = now - last_refill
        tokens = math.min(capacity, tokens + elapsed * refill_rate / 60)
        
        if tokens >= requested then
            tokens = tokens - requested
            redis.call('hmset', key, 'tokens', tokens, 'last_refill', now)
            redis.call('expire', key, 120)
            return 1  -- 放行
        else
            redis.call('hmset', key, 'tokens', tokens, 'last_refill', now)
            redis.call('expire', key, 120)
            return 0  -- 拒绝
        end
    """;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        TenantContext ctx = exchange.getAttribute("X-Tenant-Context");
        if (ctx == null) return chain.filter(exchange);
        
        return checkRateLimit(ctx)
            .flatMap(allowed -> {
                if (!allowed) {
                    return rateLimited(exchange, ctx);
                }
                return chain.filter(exchange);
            });
    }
    
    private Mono<Boolean> checkRateLimit(TenantContext ctx) {
        long now = Instant.now().getEpochSecond();
        
        // L2: 租户 RPM 限流
        Mono<Boolean> tenantCheck = executeTokenBucket(
            "rate:tenant:" + ctx.getTenantId() + ":rpm",
            ctx.getRateLimitRpm(), ctx.getRateLimitRpm(), now, 1
        );
        
        // L3: API Key RPM 限流
        Mono<Boolean> keyCheck = executeTokenBucket(
            "rate:key:" + ctx.getApiKeyId() + ":rpm",
            ctx.getKeyRateLimitRpm(), ctx.getKeyRateLimitRpm(), now, 1
        );
        
        // 两级限流都通过才放行
        return Mono.zip(tenantCheck, keyCheck)
            .map(tuple -> tuple.getT1() && tuple.getT2());
    }
    
    private Mono<Boolean> executeTokenBucket(
            String key, int capacity, int refillRate, long now, int requested) {
        return redisTemplate.execute(
            RedisScript.of(TOKEN_BUCKET_SCRIPT, Long.class),
            List.of(key),
            String.valueOf(capacity),
            String.valueOf(refillRate),
            String.valueOf(now),
            String.valueOf(requested)
        ).next().map(result -> result == 1L);
    }
    
    private Mono<Void> rateLimited(ServerWebExchange exchange, TenantContext ctx) {
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().add("X-RateLimit-Limit", 
            String.valueOf(ctx.getRateLimitRpm()));
        exchange.getResponse().getHeaders().add("Retry-After", "60");
        
        byte[] body = """
            {"error":{"message":"Rate limit exceeded","type":"rate_limit_error"}}
            """.getBytes();
        return exchange.getResponse().writeWith(
            Mono.just(exchange.getResponse().bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() {
        return -80;  // 认证之后
    }
}
```

### 5.3 智能路由引擎 (SmartRouter)

```java
/**
 * 智能路由引擎
 * 
 * 路由策略:
 * 1. COST_OPTIMIZED  — 成本优先：选最便宜的可用模型
 * 2. QUALITY_FIRST   — 质量优先：选最高优先级模型
 * 3. LATENCY_FIRST   — 延迟优先：选历史平均延迟最低的模型
 * 4. WEIGHTED_RANDOM  — 加权随机：按权重分配流量
 * 5. FALLBACK_CHAIN   — 降级链路：主 → 备1 → 备2
 */
@Service
public class SmartRouter {

    @Autowired
    private ModelConfigRepository modelConfigRepo;
    @Autowired
    private RoutingRuleRepository routingRuleRepo;
    @Autowired
    private ModelHealthService healthService;
    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;

    /**
     * 核心路由决策
     */
    public Mono<RoutingDecision> route(RoutingRequest request) {
        return findMatchingRules(request)
            .flatMap(rules -> {
                if (rules.isEmpty()) {
                    // 无匹配规则 → 默认直接路由
                    return defaultRoute(request);
                }
                // 按优先级执行第一个匹配的规则
                RoutingRule rule = rules.get(0);
                return executeRule(rule, request);
            });
    }

    private Mono<RoutingDecision> executeRule(RoutingRule rule, 
                                               RoutingRequest request) {
        return switch (rule.getRuleType()) {
            case "COST_OPTIMIZED" -> costOptimizedRoute(rule, request);
            case "QUALITY_FIRST" -> qualityFirstRoute(rule, request);
            case "LATENCY_FIRST" -> latencyFirstRoute(rule, request);
            case "WEIGHTED_RANDOM" -> weightedRandomRoute(rule, request);
            case "FALLBACK_CHAIN" -> fallbackChainRoute(rule, request);
            default -> defaultRoute(request);
        };
    }

    /**
     * 成本优先路由 — 选最便宜的健康模型
     */
    private Mono<RoutingDecision> costOptimizedRoute(RoutingRule rule, 
                                                      RoutingRequest request) {
        List<Long> candidateIds = rule.getCandidateModelIds();
        
        return modelConfigRepo.findAllByIdIn(candidateIds)
            .filter(m -> "ACTIVE".equals(m.getStatus()))
            .filterWhen(m -> healthService.isHealthy(m.getId()))
            .collectSortedList(Comparator.comparingInt(
                m -> m.getInputPricePerMtok() + m.getOutputPricePerMtok()))
            .map(models -> {
                if (models.isEmpty()) {
                    throw new NoAvailableModelException("No healthy model available");
                }
                ModelConfig selected = models.get(0);  // 最便宜的
                return new RoutingDecision(selected, rule.getId(), "COST_OPTIMIZED");
            });
    }

    /**
     * 降级链路 — 按顺序尝试，前一个失败自动切下一个
     */
    private Mono<RoutingDecision> fallbackChainRoute(RoutingRule rule, 
                                                      RoutingRequest request) {
        List<Long> chain = rule.getFallbackChain();
        
        return Flux.fromIterable(chain)
            .concatMap(modelId -> modelConfigRepo.findById(modelId)
                .filterWhen(m -> healthService.isHealthy(m.getId())))
            .next()  // 第一个健康的模型
            .map(model -> new RoutingDecision(model, rule.getId(), "FALLBACK"))
            .switchIfEmpty(Mono.error(
                new NoAvailableModelException("All fallback models unavailable")));
    }
    
    /**
     * 加权随机路由 — 按 weight 分配流量
     */
    private Mono<RoutingDecision> weightedRandomRoute(RoutingRule rule,
                                                       RoutingRequest request) {
        return modelConfigRepo.findAllByIdIn(rule.getCandidateModelIds())
            .filter(m -> "ACTIVE".equals(m.getStatus()))
            .filterWhen(m -> healthService.isHealthy(m.getId()))
            .collectList()
            .map(models -> {
                int totalWeight = models.stream()
                    .mapToInt(ModelConfig::getWeight).sum();
                int random = ThreadLocalRandom.current().nextInt(totalWeight);
                int cumulative = 0;
                for (ModelConfig m : models) {
                    cumulative += m.getWeight();
                    if (random < cumulative) {
                        return new RoutingDecision(m, rule.getId(), "WEIGHTED_RANDOM");
                    }
                }
                return new RoutingDecision(models.get(0), rule.getId(), "WEIGHTED_RANDOM");
            });
    }
}
```

### 5.4 模型适配器 + 流式透传 (ModelAdapter)

```java
/**
 * 统一模型适配器 — 协议转换 + SSE 流式透传
 * 
 * 对外统一暴露 OpenAI 兼容协议
 * 对内适配不同模型提供商的 API 格式
 */
@Service
public class ModelProxyService {

    @Autowired
    private WebClient.Builder webClientBuilder;
    @Autowired
    private ModelAdapterFactory adapterFactory;
    @Autowired
    private MeteringService meteringService;

    /**
     * 非流式请求
     */
    public Mono<ChatCompletionResponse> chat(ChatCompletionRequest request, 
                                              RoutingDecision decision) {
        ModelConfig model = decision.getModel();
        ModelAdapter adapter = adapterFactory.getAdapter(model.getProviderType());
        
        // 请求协议转换
        Object upstreamRequest = adapter.convertRequest(request, model);
        
        long startTime = System.nanoTime();
        
        return webClientBuilder.build()
            .post()
            .uri(adapter.getEndpoint(model))
            .headers(h -> adapter.setHeaders(h, model))
            .bodyValue(upstreamRequest)
            .retrieve()
            .bodyToMono(String.class)
            .timeout(Duration.ofMillis(model.getDefaultTimeoutMs()))
            .map(body -> adapter.parseResponse(body))
            .doOnSuccess(resp -> {
                long latencyMs = (System.nanoTime() - startTime) / 1_000_000;
                // 异步计量
                meteringService.record(request, resp, decision, latencyMs)
                    .subscribe();
            })
            .onErrorResume(TimeoutException.class, e -> 
                Mono.error(new UpstreamTimeoutException(model.getModelName())))
            .retryWhen(Retry.backoff(2, Duration.ofMillis(500))
                .filter(e -> isRetryable(e))
                .doBeforeRetry(signal -> 
                    log.warn("Retry #{} for model {}", 
                        signal.totalRetries(), model.getModelName())));
    }

    /**
     * SSE 流式请求 — 核心透传逻辑
     */
    public Flux<ServerSentEvent<String>> streamChat(
            ChatCompletionRequest request, 
            RoutingDecision decision) {
        ModelConfig model = decision.getModel();
        ModelAdapter adapter = adapterFactory.getAdapter(model.getProviderType());
        
        Object upstreamRequest = adapter.convertStreamRequest(request, model);
        long startTime = System.nanoTime();
        AtomicInteger totalTokens = new AtomicInteger(0);
        AtomicBoolean firstToken = new AtomicBoolean(false);
        AtomicLong ttft = new AtomicLong(0);
        
        return webClientBuilder.build()
            .post()
            .uri(adapter.getEndpoint(model))
            .headers(h -> adapter.setHeaders(h, model))
            .bodyValue(upstreamRequest)
            .retrieve()
            .bodyToFlux(String.class)
            .timeout(Duration.ofMillis(model.getDefaultTimeoutMs()))
            .filter(line -> line.startsWith("data:") && !line.equals("data: [DONE]"))
            .map(line -> {
                // 记录首字延迟
                if (firstToken.compareAndSet(false, true)) {
                    ttft.set((System.nanoTime() - startTime) / 1_000_000);
                }
                
                // 协议转换
                String converted = adapter.convertStreamChunk(line, model);
                totalTokens.incrementAndGet();
                
                return ServerSentEvent.<String>builder()
                    .data(converted)
                    .build();
            })
            .concatWith(Flux.just(
                ServerSentEvent.<String>builder()
                    .data("[DONE]")
                    .build()
            ))
            .doOnComplete(() -> {
                long latencyMs = (System.nanoTime() - startTime) / 1_000_000;
                meteringService.recordStream(
                    request, decision, totalTokens.get(), 
                    ttft.get(), latencyMs
                ).subscribe();
            });
    }
}
```

### 5.5 Token 计量与成本计算 (MeteringService)

```java
/**
 * Token 计量与成本计算服务
 * 
 * 设计要点:
 * 1. 异步写入，不阻塞请求响应
 * 2. 批量聚合写入 PostgreSQL (每 5s 或满 100 条)
 * 3. 实时更新 Redis 中的用量计数器
 * 4. 每日定时任务汇总到 usage_daily 表
 */
@Service
public class MeteringService {

    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;
    @Autowired
    private RequestLogRepository logRepository;

    // 批量写入缓冲
    private final Sinks.Many<RequestLog> logSink = Sinks.many().multicast()
        .onBackpressureBuffer(10000);

    @PostConstruct
    public void init() {
        // 批量写入：每 5 秒或满 100 条写一次
        logSink.asFlux()
            .bufferTimeout(100, Duration.ofSeconds(5))
            .flatMap(batch -> logRepository.saveAll(batch).then())
            .subscribe();
    }

    public Mono<Void> record(ChatCompletionRequest request,
                              ChatCompletionResponse response,
                              RoutingDecision decision,
                              long latencyMs) {
        ModelConfig model = decision.getModel();
        
        int promptTokens = response.getUsage().getPromptTokens();
        int completionTokens = response.getUsage().getCompletionTokens();
        
        // 成本计算（分）
        int costCents = calculateCost(model, promptTokens, completionTokens);
        
        // 构建日志
        RequestLog log = RequestLog.builder()
            .requestId(UUID.randomUUID().toString())
            .tenantId(decision.getTenantId())
            .apiKeyId(decision.getApiKeyId())
            .requestedModel(request.getModel())
            .actualModelId(model.getId())
            .actualProvider(model.getProviderName())
            .promptTokens(promptTokens)
            .completionTokens(completionTokens)
            .totalTokens(promptTokens + completionTokens)
            .costCents(costCents)
            .totalLatencyMs((int) latencyMs)
            .statusCode(200)
            .routingRuleId(decision.getRuleId())
            .isStream(false)
            .build();
        
        // 异步写入缓冲
        logSink.tryEmitNext(log);
        
        // 实时更新 Redis 用量计数器
        String dateKey = LocalDate.now().toString();
        return Mono.when(
            redisTemplate.opsForHash().increment(
                "usage:" + decision.getTenantId() + ":" + dateKey,
                "total_tokens", promptTokens + completionTokens),
            redisTemplate.opsForHash().increment(
                "usage:" + decision.getTenantId() + ":" + dateKey,
                "cost_cents", costCents),
            redisTemplate.opsForHash().increment(
                "usage:" + decision.getTenantId() + ":" + dateKey,
                "request_count", 1)
        ).then();
    }
    
    /**
     * 成本计算
     */
    private int calculateCost(ModelConfig model, int promptTokens, 
                               int completionTokens) {
        // 价格单位: 每百万 Token 多少分
        int inputCost = (int) ((long) promptTokens * model.getInputPricePerMtok() 
                               / 1_000_000);
        int outputCost = (int) ((long) completionTokens * model.getOutputPricePerMtok() 
                                / 1_000_000);
        return inputCost + outputCost;
    }
}
```

### 5.6 熔断与降级 (CircuitBreaker)

```java
/**
 * 基于 Resilience4j 的模型级别熔断
 * 
 * 熔断策略:
 * - 失败率 > 50% → 打开熔断器 → 30s 后半开尝试
 * - 慢调用(> 30s) > 80% → 打开熔断器
 * - 熔断打开时 → 自动路由到 Fallback 模型
 */
@Service
public class CircuitBreakerService {

    private final ConcurrentMap<Long, CircuitBreaker> breakers = 
        new ConcurrentHashMap<>();

    public CircuitBreaker getOrCreate(ModelConfig model) {
        return breakers.computeIfAbsent(model.getId(), id -> {
            CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(
                    (float) (model.getFailureRateThreshold() * 100))
                .slowCallDurationThreshold(
                    Duration.ofMillis(model.getSlowCallThresholdMs()))
                .slowCallRateThreshold(80)
                .slidingWindowType(SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(20)
                .minimumNumberOfCalls(5)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(3)
                .build();
            
            CircuitBreaker cb = CircuitBreaker.of(
                "model-" + model.getId(), config);
            
            // 注册事件监听
            cb.getEventPublisher()
                .onStateTransition(event -> {
                    log.warn("Circuit breaker [{}] state: {} -> {}",
                        model.getModelName(),
                        event.getStateTransition().getFromState(),
                        event.getStateTransition().getToState());
                    
                    // 熔断打开时发告警
                    if (event.getStateTransition().getToState() == State.OPEN) {
                        alertService.sendAlert(
                            AlertSeverity.WARNING,
                            "Model " + model.getModelName() + " circuit breaker OPEN"
                        );
                    }
                });
            
            return cb;
        });
    }
    
    /**
     * 执行带熔断保护的模型调用
     */
    public <T> Mono<T> execute(ModelConfig model, Mono<T> action, 
                                Mono<T> fallback) {
        CircuitBreaker cb = getOrCreate(model);
        
        return Mono.defer(() -> {
            if (cb.tryAcquirePermission()) {
                long start = System.nanoTime();
                return action
                    .doOnSuccess(r -> {
                        long duration = System.nanoTime() - start;
                        cb.onSuccess(duration, TimeUnit.NANOSECONDS);
                    })
                    .doOnError(e -> {
                        long duration = System.nanoTime() - start;
                        cb.onError(duration, TimeUnit.NANOSECONDS, e);
                    });
            } else {
                log.warn("Circuit breaker OPEN for model: {}", 
                    model.getModelName());
                return fallback;
            }
        });
    }
}
```

### 5.7 健康检查服务

```java
/**
 * 模型健康检查
 * 每 30 秒检查一次所有活跃模型的健康状态
 */
@Service
public class ModelHealthService {

    @Autowired
    private ModelConfigRepository modelConfigRepo;
    @Autowired
    private ReactiveRedisTemplate<String, String> redisTemplate;
    @Autowired
    private WebClient.Builder webClientBuilder;

    @Scheduled(fixedRate = 30000)
    public void healthCheck() {
        modelConfigRepo.findAllActive()
            .flatMap(this::checkModel)
            .subscribe();
    }

    private Mono<Void> checkModel(ModelConfig model) {
        long start = System.nanoTime();
        
        return webClientBuilder.build()
            .get()
            .uri(model.getProvider().getHealthCheckUrl())
            .retrieve()
            .bodyToMono(String.class)
            .timeout(Duration.ofSeconds(10))
            .flatMap(body -> {
                long latency = (System.nanoTime() - start) / 1_000_000;
                return markHealthy(model.getId(), latency);
            })
            .onErrorResume(e -> markUnhealthy(model.getId(), e.getMessage()));
    }

    public Mono<Boolean> isHealthy(Long modelId) {
        return redisTemplate.opsForValue()
            .get("health:" + modelId)
            .map("1"::equals)
            .defaultIfEmpty(true);  // 无记录默认健康
    }

    private Mono<Void> markHealthy(Long modelId, long latencyMs) {
        return redisTemplate.opsForValue()
            .set("health:" + modelId, "1", Duration.ofMinutes(2))
            .then();
    }

    private Mono<Void> markUnhealthy(Long modelId, String error) {
        log.error("Model {} health check failed: {}", modelId, error);
        return redisTemplate.opsForValue()
            .set("health:" + modelId, "0", Duration.ofMinutes(2))
            .then();
    }
}
```

---

## 六、统一 API 接口设计

### 6.1 对外 API（OpenAI 兼容）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /v1/chat/completions | Chat 对话（支持 stream） |
| POST | /v1/embeddings | 文本向量化 |
| GET | /v1/models | 查看可用模型列表 |

### 6.2 管理 API

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| POST | /admin/tenants | 创建租户 | ADMIN |
| POST | /admin/tenants/{id}/keys | 创建 API Key | ADMIN |
| GET | /admin/tenants/{id}/usage | 查看用量统计 | ADMIN |
| POST | /admin/models | 添加模型配置 | ADMIN |
| PUT | /admin/models/{id} | 更新模型配置 | ADMIN |
| POST | /admin/routing-rules | 创建路由规则 | ADMIN |
| GET | /admin/dashboard/overview | 全局概览数据 | ADMIN |
| GET | /admin/dashboard/costs | 成本分析 | ADMIN |
| GET | /admin/health | 各模型健康状态 | ADMIN |
| GET | /actuator/prometheus | Prometheus 指标 | SYSTEM |

---

## 七、项目目录结构

```
modelgate/
├── docker-compose.yml
├── docs/
│   ├── architecture.md
│   └── api-reference.md
├── sql/
│   ├── schema.sql
│   └── init-data.sql
│
├── modelgate-server/                     # 主服务
│   ├── pom.xml
│   └── src/main/java/com/modelgate/
│       ├── ModelGateApplication.java
│       │
│       ├── config/
│       │   ├── GatewayConfig.java         # 网关路由配置
│       │   ├── RedisConfig.java
│       │   ├── Resilience4jConfig.java    # 熔断配置
│       │   ├── WebClientConfig.java       # HTTP 客户端配置
│       │   └── SecurityConfig.java
│       │
│       ├── filter/                        # 网关过滤器链
│       │   ├── AuthGatewayFilter.java     # 认证 [-100]
│       │   ├── RateLimitFilter.java       # 限流 [-80]
│       │   ├── RoutingFilter.java         # 智能路由 [-60]
│       │   ├── CircuitBreakerFilter.java  # 熔断 [-40]
│       │   ├── ProxyFilter.java           # 模型代理 [-20]
│       │   ├── MeteringPostFilter.java    # 计量 [100]
│       │   └── AuditLogFilter.java        # 审计 [200]
│       │
│       ├── router/                        # 路由引擎
│       │   ├── SmartRouter.java
│       │   ├── strategy/
│       │   │   ├── CostOptimizedStrategy.java
│       │   │   ├── QualityFirstStrategy.java
│       │   │   ├── WeightedRandomStrategy.java
│       │   │   ├── LatencyFirstStrategy.java
│       │   │   └── FallbackChainStrategy.java
│       │   └── RoutingDecision.java
│       │
│       ├── adapter/                       # 模型协议适配器
│       │   ├── ModelAdapter.java          # 接口
│       │   ├── ModelAdapterFactory.java
│       │   ├── OpenAIAdapter.java
│       │   ├── DashScopeAdapter.java      # 通义千问
│       │   ├── QianFanAdapter.java        # 文心一言
│       │   └── VLLMAdapter.java           # 本地 vLLM
│       │
│       ├── service/
│       │   ├── ModelProxyService.java     # 模型代理 + 流式透传
│       │   ├── MeteringService.java       # Token 计量
│       │   ├── CircuitBreakerService.java # 熔断管理
│       │   ├── ModelHealthService.java    # 健康检查
│       │   ├── AlertService.java          # 告警服务
│       │   └── UsageAggregationService.java # 用量汇总定时任务
│       │
│       ├── controller/
│       │   ├── AdminTenantController.java
│       │   ├── AdminModelController.java
│       │   ├── AdminRoutingController.java
│       │   ├── AdminDashboardController.java
│       │   └── HealthController.java
│       │
│       ├── domain/
│       │   ├── entity/                    # JPA 实体
│       │   ├── dto/                       # 请求/响应 DTO
│       │   ├── vo/
│       │   └── enums/
│       │
│       ├── repository/                    # Spring Data R2DBC
│       │   ├── TenantRepository.java
│       │   ├── ApiKeyRepository.java
│       │   ├── ModelConfigRepository.java
│       │   ├── RoutingRuleRepository.java
│       │   ├── RequestLogRepository.java
│       │   └── UsageDailyRepository.java
│       │
│       └── common/
│           ├── Result.java
│           ├── GlobalExceptionHandler.java
│           ├── TenantContext.java
│           └── CryptoUtils.java           # AES 加解密
│
└── modelgate-dashboard/                   # 管理面板（可选）
    └── ...
```

---

## 八、Docker Compose 一键部署

```yaml
version: '3.8'
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: modelgate
      POSTGRES_USER: admin
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    ports:
      - "5432:5432"
    volumes:
      - ./sql/schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
      - ./sql/init-data.sql:/docker-entrypoint-initdb.d/02-init.sql
      - pg_data:/var/lib/postgresql/data

  redis:
    image: redis:7-alpine
    command: >
      redis-server 
      --requirepass ${REDIS_PASSWORD} 
      --maxmemory 512mb 
      --maxmemory-policy allkeys-lru
    ports:
      - "6379:6379"

  modelgate:
    build: ./modelgate-server
    depends_on:
      - postgres
      - redis
    environment:
      SPRING_PROFILES_ACTIVE: docker
      DB_URL: r2dbc:postgresql://postgres:5432/modelgate
      REDIS_HOST: redis
      REDIS_PASSWORD: ${REDIS_PASSWORD}
    ports:
      - "8080:8080"
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3

  prometheus:
    image: prom/prometheus
    ports:
      - "9090:9090"
    volumes:
      - ./configs/prometheus.yml:/etc/prometheus/prometheus.yml

  grafana:
    image: grafana/grafana
    ports:
      - "3000:3000"
    environment:
      GF_SECURITY_ADMIN_PASSWORD: ${GRAFANA_PASSWORD}
    depends_on:
      - prometheus

volumes:
  pg_data:
```

---

## 九、监控指标设计

### 9.1 Micrometer 自定义指标

```java
@Component
public class GatewayMetrics {

    private final MeterRegistry registry;

    // 请求计数器（按租户、模型、状态分维度）
    public void recordRequest(String tenant, String model, int status) {
        registry.counter("gateway.requests.total",
            "tenant", tenant,
            "model", model,
            "status", String.valueOf(status)
        ).increment();
    }

    // Token 用量计数器
    public void recordTokens(String tenant, String model, 
                              int promptTokens, int completionTokens) {
        registry.counter("gateway.tokens.prompt",
            "tenant", tenant, "model", model
        ).increment(promptTokens);
        
        registry.counter("gateway.tokens.completion",
            "tenant", tenant, "model", model
        ).increment(completionTokens);
    }

    // 延迟直方图
    public void recordLatency(String model, long latencyMs) {
        registry.timer("gateway.request.duration",
            "model", model
        ).record(latencyMs, TimeUnit.MILLISECONDS);
    }
    
    // TTFT 直方图
    public void recordTtft(String model, long ttftMs) {
        registry.timer("gateway.ttft.duration",
            "model", model
        ).record(ttftMs, TimeUnit.MILLISECONDS);
    }

    // 成本累计
    public void recordCost(String tenant, String model, int costCents) {
        registry.counter("gateway.cost.cents",
            "tenant", tenant, "model", model
        ).increment(costCents);
    }
    
    // 熔断器状态
    public void recordCircuitBreakerState(String model, String state) {
        registry.gauge("gateway.circuit_breaker.state",
            Tags.of("model", model, "state", state), 
            state.equals("OPEN") ? 1 : 0);
    }
}
```

### 9.2 Grafana Dashboard 面板设计

| 面板 | 指标 | 可视化类型 |
|------|------|-----------|
| 全局概览 | 总 QPS、总 Token/min、总成本/天 | 大数字卡片 |
| 请求趋势 | gateway.requests.total rate | 时序折线图 |
| 延迟分布 | gateway.request.duration p50/p90/p99 | 热力图 |
| 模型健康 | 各模型熔断器状态 | 状态灯 |
| 租户用量 Top-10 | 按 tenant Token 排序 | 柱状图 |
| 成本趋势 | gateway.cost.cents 按日累计 | 面积图 |
| 错误率 | status=5xx / total | 仪表盘 |

---

