# ModelGate — AI 模型统一 API 网关 & 智能调度平台

企业级 AI 模型网关，统一管理多个 LLM 提供商，提供 OpenAI 兼容 API、智能路由、熔断降级、Token 计量和全链路监控。

## 架构概览

```
                          ┌─────────────────────────────────────────────────┐
                          │              ModelGate Server                   │
                          │                                                │
  Client Request          │  ┌──────┐  ┌──────┐  ┌───────┐  ┌──────────┐  │
  (OpenAI 兼容)  ────────►│  │ Auth │─►│ Rate │─►│ Route │─►│  Proxy   │  │
                          │  │Filter│  │Limit │  │Filter │  │ Filter   │  │
                          │  └──┬───┘  └──┬───┘  └───┬───┘  └────┬─────┘  │
                          │     │         │          │            │         │
                          │     ▼         ▼          ▼            ▼         │
                          │  ┌──────────────────────────────────────────┐   │
                          │  │            核心服务层                      │   │
                          │  │                                          │   │
                          │  │  SmartRouter    ModelProxyService        │   │
                          │  │  (5 策略)       (SSE 流式透传)            │   │
                          │  │                                          │   │
                          │  │  CircuitBreaker  MeteringService         │   │
                          │  │  (Resilience4j)  (异步批量写入)            │   │
                          │  │                                          │   │
                          │  │  ModelHealth     AlertService            │   │
                          │  │  (30s 健康检查)   (预算/熔断告警)           │   │
                          │  └──────────────────────────────────────────┘   │
                          │              │              │                   │
                          └──────────────┼──────────────┼───────────────────┘
                                         │              │
                    ┌────────────────────┼──────────────┼────────────────────┐
                    │                    ▼              ▼                    │
                    │              ┌──────────┐  ┌──────────┐               │
                    │              │PostgreSQL│  │  Redis    │               │
                    │              │ (R2DBC)  │  │(Reactive) │               │
                    │              └──────────┘  └──────────┘               │
                    │                                                       │
                    │         ┌──────────────────────────────────┐          │
                    │         │         模型适配器层               │          │
                    │         │                                    │          │
                    │         │  OpenAI  DashScope  QianFan  vLLM │          │
                    │         └──────┬───────┬────────┬──────┬───┘          │
                    │                │       │        │      │              │
                    └────────────────┼───────┼────────┼──────┼──────────────┘
                                     ▼       ▼        ▼      ▼
                               ┌─────────┐ ┌────┐ ┌────┐ ┌──────┐
                               │ OpenAI  │ │通义 │ │文心 │ │ vLLM │
                               │ Claude  │ │千问 │ │一言 │ │Ollama│
                               └─────────┘ └────┘ └────┘ └──────┘
```

## 技术栈

| 层次 | 技术 | 版本 |
|------|------|------|
| 运行时 | JDK | 17 |
| 框架 | Spring Boot | 3.2.5 |
| 网关 | Spring Cloud Gateway | WebFlux 响应式 |
| 数据库 | PostgreSQL | 16+ (R2DBC 响应式) |
| 缓存 | Redis | 7 (Reactive Lettuce) |
| 熔断 | Resilience4j | 2.2.0 |
| 监控 | Micrometer + Prometheus | - |
| 可视化 | Grafana | 10.4 |
| 文档 | SpringDoc OpenAPI | 2.5.0 |

## 核心特性

### 1. 统一 API 协议
- 对外暴露 OpenAI 兼容 `/v1/chat/completions` 接口
- 内部自动适配各家 API 格式差异（OpenAI / 通义千问 / 文心一言 / vLLM）

### 2. 多租户认证与限流
- API Key 认证（SHA-256 哈希存储，Redis 缓存 30min）
- Redis Lua 令牌桶分布式限流（租户级 + Key 级双层）

### 3. 智能路由引擎（5 种策略）
| 策略 | 说明 |
|------|------|
| `COST_OPTIMIZED` | 成本优先，选最便宜模型 |
| `QUALITY_FIRST` | 质量优先，按优先级+权重排序 |
| `LATENCY_FIRST` | 延迟优先，选历史延迟最低模型 |
| `WEIGHTED_RANDOM` | 加权随机负载均衡 |
| `FALLBACK_CHAIN` | 降级链，按顺序逐个尝试 |

### 4. 熔断与健康检查
- Resilience4j 模型级熔断（失败率 >50% / 慢调用 >80%）
- 30s 定时健康检查，连续失败 3 次标记不健康
- 熔断打开自动触发告警

### 5. Token 计量与成本分析
- 异步批量写入（Sinks.Many + bufferTimeout）
- Redis 实时用量计数器
- 每日定时汇总 + 预算告警（80%/100%）

### 6. SSE 流式透传
- WebClient → SSE Flux → 逐 chunk 协议转换
- TTFT（首 Token 延迟）精确记录
- Per-model 超时 + 指数退避重试（最多 2 次）

### 7. 全链路监控
- Micrometer 自定义指标：请求数/Token/延迟/TTFT/成本/熔断器
- Prometheus 采集 + Grafana 可视化
- P50/P90/P95/P99 延迟分位数

## 项目结构

```
modelgate/
├── Dockerfile                    # 多阶段构建
├── docker-compose.yml            # 一键部署编排
├── configs/
│   └── prometheus.yml            # Prometheus 抓取配置
├── sql/
│   └── schema.sql                # PostgreSQL 完整 Schema (10 表 + 分区)
├── modelgate-server/
│   └── src/main/java/com/modelgate/server/
│       ├── ModelgateServerApplication.java
│       ├── adapter/              # 模型协议适配器
│       │   ├── ModelAdapter.java           # 适配器接口
│       │   ├── ModelAdapterFactory.java    # 工厂
│       │   ├── OpenAIAdapter.java          # OpenAI 兼容
│       │   ├── DashScopeAdapter.java       # 通义千问
│       │   ├── QianFanAdapter.java         # 文心一言
│       │   └── VLLMAdapter.java            # vLLM/Ollama
│       ├── common/               # 通用工具
│       │   ├── Result.java                 # 统一响应
│       │   ├── TenantContext.java           # 租户上下文
│       │   ├── CryptoUtils.java            # SHA-256/AES
│       │   └── GlobalExceptionHandler.java
│       ├── config/               # 配置
│       │   ├── RedisConfig.java
│       │   ├── WebClientConfig.java        # 连接池+超时
│       │   ├── GatewayMetrics.java         # Micrometer 指标
│       │   └── Resilience4jConfig.java
│       ├── controller/           # 管理 API
│       │   ├── AdminTenantController.java
│       │   ├── AdminModelController.java
│       │   ├── AdminRoutingController.java
│       │   ├── AdminDashboardController.java
│       │   └── HealthController.java
│       ├── domain/               # 领域模型
│       │   ├── dto/              # 请求/响应 DTO
│       │   ├── entity/           # 数据库实体 (10 个)
│       │   ├── enums/            # 枚举 (6 个)
│       │   └── vo/               # 视图对象
│       ├── filter/               # Gateway 过滤器链
│       │   ├── AuthGatewayFilter.java      # 认证 (order=-100)
│       │   ├── RateLimitFilter.java        # 限流 (order=-80)
│       │   ├── RoutingFilter.java          # 路由 (order=-60)
│       │   ├── CircuitBreakerFilter.java   # 熔断 (order=-40)
│       │   ├── ProxyFilter.java            # 代理 (order=-20)
│       │   ├── MeteringPostFilter.java     # 计量 (order=100)
│       │   └── AuditLogFilter.java         # 审计 (order=200)
│       ├── repository/           # R2DBC 响应式仓储 (9 个)
│       ├── router/               # 智能路由引擎
│       │   ├── SmartRouter.java
│       │   ├── RoutingRequest.java
│       │   ├── RoutingDecision.java
│       │   └── strategy/         # 5 种路由策略
│       └── service/              # 业务服务
│           ├── ModelProxyService.java       # 核心代理+SSE
│           ├── CircuitBreakerService.java   # 熔断管理
│           ├── MeteringService.java         # Token 计量
│           ├── ModelHealthService.java      # 健康检查
│           ├── AlertService.java            # 告警
│           └── UsageAggregationService.java # 每日汇总
└── modelgate-dashboard/          # 前端管理面板 (待开发)
```

## 快速部署

### 前置条件

- Docker 20.10+
- Docker Compose 2.0+

### 一键启动

```bash
# 克隆项目
git clone <repo-url> modelgate
cd modelgate

# 启动全部服务
docker compose up -d

# 查看日志
docker compose logs -f modelgate
```

服务启动后访问：

| 服务 | 地址 | 说明 |
|------|------|------|
| ModelGate API | http://localhost:8080 | 网关 API |
| Swagger UI | http://localhost:8080/swagger-ui.html | API 文档 |
| Prometheus | http://localhost:9090 | 指标查询 |
| Grafana | http://localhost:3000 | 监控面板 (admin/modelgate) |
| PostgreSQL | localhost:5432 | 数据库 (postgres/postgres) |
| Redis | localhost:6379 | 缓存 |

### 本地开发

```bash
# 仅启动依赖服务
docker compose up -d postgres redis

# 本地运行（JDK 17）
cd modelgate-server
mvn spring-boot:run
```

## API 示例

### 1. 创建租户

```bash
curl -X POST http://localhost:8080/admin/tenants \
  -H "Content-Type: application/json" \
  -d '{
    "name": "ai-team",
    "description": "AI 研发团队",
    "contactEmail": "ai@company.com",
    "monthlyBudgetCents": 1000000
  }'
```

### 2. 创建 API Key

```bash
curl -X POST http://localhost:8080/admin/tenants/1/keys \
  -H "Content-Type: application/json" \
  -d '{
    "name": "dev-key",
    "rateLimitRpm": 120,
    "rateLimitTpm": 200000
  }'

# 响应（仅此一次返回明文 Key）:
# {"code":200,"data":{"id":1,"key":"mg-a1b2c3d4e5f6...","keyPrefix":"mg-a1b2..."}}
```

### 3. 添加模型提供商

```bash
curl -X POST http://localhost:8080/admin/providers \
  -H "Content-Type: application/json" \
  -d '{
    "name": "openai",
    "displayName": "OpenAI",
    "baseUrl": "https://api.openai.com",
    "apiKeyEncrypted": "sk-xxxx",
    "protocolType": "OPENAI_COMPATIBLE"
  }'
```

### 4. 添加模型配置

```bash
curl -X POST http://localhost:8080/admin/models \
  -H "Content-Type: application/json" \
  -d '{
    "providerId": 1,
    "modelName": "gpt-4o",
    "upstreamModel": "gpt-4o",
    "modelType": "CHAT",
    "inputPricePerMtok": 250,
    "outputPricePerMtok": 1000,
    "defaultTimeoutMs": 60000,
    "weight": 100,
    "priority": 0
  }'
```

### 5. 创建路由规则

```bash
curl -X POST http://localhost:8080/admin/routing-rules \
  -H "Content-Type: application/json" \
  -d '{
    "name": "cost-optimized-gpt",
    "ruleType": "COST_OPTIMIZED",
    "matchCondition": "{\"model_pattern\":\"gpt-*\"}",
    "routeConfig": "{\"candidates\":[1,2,3]}",
    "priority": 10
  }'
```

### 6. Chat Completions（非流式）

```bash
curl http://localhost:8080/v1/chat/completions \
  -H "Authorization: Bearer mg-a1b2c3d4e5f6..." \
  -H "Content-Type: application/json" \
  -d '{
    "model": "gpt-4o",
    "messages": [
      {"role": "system", "content": "You are a helpful assistant."},
      {"role": "user", "content": "Hello!"}
    ]
  }'
```

### 7. Chat Completions（SSE 流式）

```bash
curl http://localhost:8080/v1/chat/completions \
  -H "Authorization: Bearer mg-a1b2c3d4e5f6..." \
  -H "Content-Type: application/json" \
  -d '{
    "model": "gpt-4o",
    "messages": [{"role": "user", "content": "写一首诗"}],
    "stream": true
  }'
```

### 8. Dashboard 概览

```bash
curl http://localhost:8080/admin/dashboard/overview
# {"code":200,"data":{"todayRequests":1234,"todayTokens":567890,"todayCostCents":4500,...}}

curl "http://localhost:8080/admin/dashboard/usage?from=2026-03-01&to=2026-03-08"

curl "http://localhost:8080/admin/dashboard/costs?from=2026-03-01&to=2026-03-08"

curl "http://localhost:8080/admin/dashboard/top-tenants?limit=5"
```

### 9. 健康检查

```bash
curl http://localhost:8080/admin/health
# 各模型健康状态 + 熔断器状态

# 手动重置熔断器
curl -X POST http://localhost:8080/admin/health/1/reset-circuit-breaker
```

## 监控指标

### Prometheus 查询示例

```promql
# 请求 QPS（按模型）
rate(gateway_requests_total[5m])

# P99 延迟
histogram_quantile(0.99, rate(gateway_request_duration_seconds_bucket[5m]))

# TTFT P95
histogram_quantile(0.95, rate(gateway_ttft_duration_seconds_bucket[5m]))

# Token 吞吐量
rate(gateway_tokens_prompt_total[5m]) + rate(gateway_tokens_completion_total[5m])

# 每分钟成本
rate(gateway_cost_cents_total[1m]) * 60

# 错误率
rate(gateway_requests_total{status!="200"}[5m]) / rate(gateway_requests_total[5m])

# 熔断器打开次数
increase(gateway_circuit_breaker_transitions_total{state="OPEN"}[1h])

# 活跃请求数
gateway_active_requests
```

### Grafana Dashboard 建议面板

| 面板 | 指标 |
|------|------|
| 请求 QPS | `rate(gateway_requests_total[5m])` by model |
| 延迟分布 | P50/P90/P99 `gateway_request_duration_seconds` |
| TTFT 分布 | P50/P95 `gateway_ttft_duration_seconds` |
| Token 吞吐 | prompt + completion tokens/min |
| 成本趋势 | `gateway_cost_cents_total` by tenant |
| 错误率 | 4xx/5xx 占比 |
| 熔断器状态 | OPEN/CLOSED/HALF_OPEN 时序 |
| 活跃连接 | `gateway_active_requests` by model |

## 压测参考

### 测试环境

- 机器：4C8G Docker 容器
- 上游：Mock Server（固定 200ms 延迟）
- 工具：wrk / hey

### 参考结果

| 场景 | QPS | P50 | P99 | 错误率 |
|------|-----|-----|-----|--------|
| 非流式 chat | ~2,000 | 12ms | 45ms | 0% |
| 流式 chat | ~1,500 | 8ms (网关开销) | 35ms | 0% |
| 混合负载 | ~1,800 | 15ms | 55ms | <0.1% |

> 以上为网关层延迟（不含上游模型推理时间），实际吞吐量取决于上游提供商限制。

### 压测命令

```bash
# 安装 hey
go install github.com/rakyll/hey@latest

# 非流式压测
hey -n 10000 -c 100 -m POST \
  -H "Authorization: Bearer mg-xxxx" \
  -H "Content-Type: application/json" \
  -d '{"model":"gpt-4o","messages":[{"role":"user","content":"hi"}]}' \
  http://localhost:8080/v1/chat/completions

# wrk 压测
wrk -t4 -c100 -d30s -s bench.lua http://localhost:8080/v1/chat/completions
```

## 运维

### 数据库分区维护

request_log 按月分区，需提前创建分区表：

```sql
-- 创建 2027 年分区
CREATE TABLE request_log_2027_01 PARTITION OF request_log
    FOR VALUES FROM ('2027-01-01') TO ('2027-02-01');
-- ... 按月创建
```

### 扩缩容

```bash
# 水平扩展 ModelGate 实例
docker compose up -d --scale modelgate=3

# 需配合负载均衡器（Nginx/Traefik）使用
```

### 环境变量

| 变量 | 默认值 | 说明 |
|------|--------|------|
| `SPRING_R2DBC_URL` | `r2dbc:postgresql://postgres:5432/modelgate` | 数据库连接 |
| `SPRING_R2DBC_USERNAME` | `postgres` | 数据库用户 |
| `SPRING_R2DBC_PASSWORD` | `postgres` | 数据库密码 |
| `SPRING_DATA_REDIS_HOST` | `redis` | Redis 地址 |
| `SPRING_DATA_REDIS_PORT` | `6379` | Redis 端口 |
| `JAVA_OPTS` | 见 Dockerfile | JVM 参数 |

## License

MIT
