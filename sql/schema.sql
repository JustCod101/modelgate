-- ============================================================
-- ModelGate 数据库 Schema
-- PostgreSQL 16+
-- ============================================================

-- ============================================================
-- 1. 租户与 API Key 管理
-- ============================================================

CREATE TABLE tenant (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(128) NOT NULL UNIQUE,
    description         TEXT,
    contact_email       VARCHAR(128),
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    monthly_budget_cents BIGINT      DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  tenant IS '租户（业务线/部门）';
COMMENT ON COLUMN tenant.status IS 'ACTIVE / SUSPENDED / ARCHIVED';
COMMENT ON COLUMN tenant.monthly_budget_cents IS '月预算（分）';

CREATE TABLE api_key (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           BIGINT       NOT NULL REFERENCES tenant(id),
    key_hash            VARCHAR(64)  NOT NULL UNIQUE,
    key_prefix          VARCHAR(8)   NOT NULL,
    name                VARCHAR(128),
    permissions         JSONB        NOT NULL DEFAULT '["chat"]',
    rate_limit_rpm      INT          DEFAULT 60,
    rate_limit_tpm      INT          DEFAULT 100000,
    allowed_models      JSONB,
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    expires_at          TIMESTAMPTZ,
    last_used_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  api_key IS 'API Key 认证凭证';
COMMENT ON COLUMN api_key.key_hash IS 'SHA-256(原始 key)';
COMMENT ON COLUMN api_key.key_prefix IS '前缀标识，如 mg-xxxx';
COMMENT ON COLUMN api_key.permissions IS '权限列表: ["chat","embedding","image","admin"]';
COMMENT ON COLUMN api_key.allowed_models IS '允许调用的模型列表，null 表示全部';

CREATE INDEX idx_apikey_hash   ON api_key(key_hash);
CREATE INDEX idx_apikey_tenant ON api_key(tenant_id);

-- ============================================================
-- 2. 模型提供商与模型配置
-- ============================================================

CREATE TABLE model_provider (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(64)  NOT NULL UNIQUE,
    display_name        VARCHAR(128) NOT NULL,
    base_url            VARCHAR(512) NOT NULL,
    api_key_encrypted   VARCHAR(512),
    protocol_type       VARCHAR(32)  NOT NULL DEFAULT 'OPENAI_COMPATIBLE',
    health_check_url    VARCHAR(512),
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    config              JSONB,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  model_provider IS '模型提供商';
COMMENT ON COLUMN model_provider.name IS '标识: openai, dashscope, qianfan, local-vllm, ollama';
COMMENT ON COLUMN model_provider.api_key_encrypted IS 'AES 加密存储的 API Key';
COMMENT ON COLUMN model_provider.protocol_type IS 'OPENAI_COMPATIBLE / DASHSCOPE / QIANFAN / CUSTOM';

CREATE TABLE model_config (
    id                      BIGSERIAL PRIMARY KEY,
    provider_id             BIGINT       NOT NULL REFERENCES model_provider(id),
    model_name              VARCHAR(128) NOT NULL,
    upstream_model          VARCHAR(128) NOT NULL,
    model_type              VARCHAR(32)  NOT NULL DEFAULT 'CHAT',

    -- 成本配置（每百万 Token，单位：分）
    input_price_per_mtok    INT          NOT NULL DEFAULT 0,
    output_price_per_mtok   INT          NOT NULL DEFAULT 0,

    -- 性能配置
    max_context_length      INT          DEFAULT 128000,
    max_output_tokens       INT          DEFAULT 4096,
    default_timeout_ms      INT          DEFAULT 60000,
    max_concurrent          INT          DEFAULT 50,

    -- 路由权重
    weight                  INT          NOT NULL DEFAULT 100,
    priority                INT          NOT NULL DEFAULT 0,
    tags                    JSONB        DEFAULT '[]',

    -- 熔断配置
    circuit_breaker_enabled BOOLEAN      DEFAULT TRUE,
    failure_rate_threshold  FLOAT        DEFAULT 0.5,
    slow_call_threshold_ms  INT          DEFAULT 30000,

    status                  VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  model_config IS '模型配置';
COMMENT ON COLUMN model_config.model_name IS '对外暴露的模型名';
COMMENT ON COLUMN model_config.upstream_model IS '上游实际模型名';
COMMENT ON COLUMN model_config.model_type IS 'CHAT / EMBEDDING / IMAGE / AUDIO';
COMMENT ON COLUMN model_config.priority IS '路由优先级，0 为最高';
COMMENT ON COLUMN model_config.tags IS '标签: ["fast","cheap","quality"]';

CREATE INDEX idx_model_provider ON model_config(provider_id);
CREATE INDEX idx_model_name     ON model_config(model_name);
CREATE INDEX idx_model_type     ON model_config(model_type);

-- ============================================================
-- 3. 路由规则配置
-- ============================================================

CREATE TABLE routing_rule (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(128) NOT NULL,
    description         TEXT,
    rule_type           VARCHAR(32)  NOT NULL,
    match_condition     JSONB        NOT NULL,
    route_config        JSONB        NOT NULL,
    priority            INT          NOT NULL DEFAULT 0,
    enabled             BOOLEAN      DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  routing_rule IS '路由规则';
COMMENT ON COLUMN routing_rule.rule_type IS 'MODEL_ALIAS / COST_OPTIMIZED / QUALITY_FIRST / AB_TEST / FALLBACK_CHAIN';
COMMENT ON COLUMN routing_rule.match_condition IS '匹配条件: {"tenant_ids":[1,2],"model_pattern":"gpt-*","tags":["internal"]}';
COMMENT ON COLUMN routing_rule.route_config IS '路由配置，结构随 rule_type 变化';

CREATE INDEX idx_rule_priority ON routing_rule(priority, enabled);

-- ============================================================
-- 4. 请求日志与 Token 计量（按月分区）
-- ============================================================

CREATE TABLE request_log (
    id                  BIGSERIAL,
    request_id          VARCHAR(36)  NOT NULL,
    tenant_id           BIGINT       NOT NULL,
    api_key_id          BIGINT       NOT NULL,

    -- 请求信息
    requested_model     VARCHAR(128) NOT NULL,
    actual_model_id     BIGINT,
    actual_provider     VARCHAR(64),

    -- Token 计量
    prompt_tokens       INT          DEFAULT 0,
    completion_tokens   INT          DEFAULT 0,
    total_tokens        INT          DEFAULT 0,

    -- 成本（分）
    cost_cents          INT          DEFAULT 0,

    -- 性能指标
    ttft_ms             INT,
    total_latency_ms    INT,
    upstream_latency_ms INT,

    -- 状态
    status_code         INT          NOT NULL,
    error_type          VARCHAR(64),
    error_message       TEXT,

    -- 路由信息
    routing_rule_id     BIGINT,
    retry_count         INT          DEFAULT 0,
    is_fallback         BOOLEAN      DEFAULT FALSE,
    is_cached           BOOLEAN      DEFAULT FALSE,

    -- 流式标记
    is_stream           BOOLEAN      DEFAULT FALSE,

    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

COMMENT ON TABLE request_log IS '请求日志（按月分区）';
COMMENT ON COLUMN request_log.ttft_ms IS 'Time to First Token';

-- 2025 分区
CREATE TABLE request_log_2025_01 PARTITION OF request_log
    FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');
CREATE TABLE request_log_2025_02 PARTITION OF request_log
    FOR VALUES FROM ('2025-02-01') TO ('2025-03-01');
CREATE TABLE request_log_2025_03 PARTITION OF request_log
    FOR VALUES FROM ('2025-03-01') TO ('2025-04-01');
CREATE TABLE request_log_2025_04 PARTITION OF request_log
    FOR VALUES FROM ('2025-04-01') TO ('2025-05-01');
CREATE TABLE request_log_2025_05 PARTITION OF request_log
    FOR VALUES FROM ('2025-05-01') TO ('2025-06-01');
CREATE TABLE request_log_2025_06 PARTITION OF request_log
    FOR VALUES FROM ('2025-06-01') TO ('2025-07-01');
CREATE TABLE request_log_2025_07 PARTITION OF request_log
    FOR VALUES FROM ('2025-07-01') TO ('2025-08-01');
CREATE TABLE request_log_2025_08 PARTITION OF request_log
    FOR VALUES FROM ('2025-08-01') TO ('2025-09-01');
CREATE TABLE request_log_2025_09 PARTITION OF request_log
    FOR VALUES FROM ('2025-09-01') TO ('2025-10-01');
CREATE TABLE request_log_2025_10 PARTITION OF request_log
    FOR VALUES FROM ('2025-10-01') TO ('2025-11-01');
CREATE TABLE request_log_2025_11 PARTITION OF request_log
    FOR VALUES FROM ('2025-11-01') TO ('2025-12-01');
CREATE TABLE request_log_2025_12 PARTITION OF request_log
    FOR VALUES FROM ('2025-12-01') TO ('2026-01-01');

-- 2026 分区
CREATE TABLE request_log_2026_01 PARTITION OF request_log
    FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
CREATE TABLE request_log_2026_02 PARTITION OF request_log
    FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');
CREATE TABLE request_log_2026_03 PARTITION OF request_log
    FOR VALUES FROM ('2026-03-01') TO ('2026-04-01');
CREATE TABLE request_log_2026_04 PARTITION OF request_log
    FOR VALUES FROM ('2026-04-01') TO ('2026-05-01');
CREATE TABLE request_log_2026_05 PARTITION OF request_log
    FOR VALUES FROM ('2026-05-01') TO ('2026-06-01');
CREATE TABLE request_log_2026_06 PARTITION OF request_log
    FOR VALUES FROM ('2026-06-01') TO ('2026-07-01');
CREATE TABLE request_log_2026_07 PARTITION OF request_log
    FOR VALUES FROM ('2026-07-01') TO ('2026-08-01');
CREATE TABLE request_log_2026_08 PARTITION OF request_log
    FOR VALUES FROM ('2026-08-01') TO ('2026-09-01');
CREATE TABLE request_log_2026_09 PARTITION OF request_log
    FOR VALUES FROM ('2026-09-01') TO ('2026-10-01');
CREATE TABLE request_log_2026_10 PARTITION OF request_log
    FOR VALUES FROM ('2026-10-01') TO ('2026-11-01');
CREATE TABLE request_log_2026_11 PARTITION OF request_log
    FOR VALUES FROM ('2026-11-01') TO ('2026-12-01');
CREATE TABLE request_log_2026_12 PARTITION OF request_log
    FOR VALUES FROM ('2026-12-01') TO ('2027-01-01');

-- 查询索引（在分区表上自动传播到各子分区）
CREATE INDEX idx_log_request_id  ON request_log(request_id);
CREATE INDEX idx_log_tenant_time ON request_log(tenant_id, created_at DESC);
CREATE INDEX idx_log_model_time  ON request_log(requested_model, created_at DESC);

-- ============================================================
-- 5. Token 用量每日预聚合
-- ============================================================

CREATE TABLE usage_daily (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           BIGINT       NOT NULL,
    api_key_id          BIGINT,
    model_name          VARCHAR(128) NOT NULL,
    date                DATE         NOT NULL,

    request_count       INT          NOT NULL DEFAULT 0,
    success_count       INT          NOT NULL DEFAULT 0,
    error_count         INT          NOT NULL DEFAULT 0,

    prompt_tokens       BIGINT       NOT NULL DEFAULT 0,
    completion_tokens   BIGINT       NOT NULL DEFAULT 0,
    total_tokens        BIGINT       NOT NULL DEFAULT 0,
    cost_cents          BIGINT       NOT NULL DEFAULT 0,

    avg_latency_ms      INT          DEFAULT 0,
    p99_latency_ms      INT          DEFAULT 0,

    UNIQUE (tenant_id, api_key_id, model_name, date)
);

COMMENT ON TABLE usage_daily IS '每日用量预聚合（定时任务从 request_log 汇总）';

CREATE INDEX idx_usage_tenant_date ON usage_daily(tenant_id, date DESC);

-- ============================================================
-- 6. 模型健康状态
-- ============================================================

CREATE TABLE model_health (
    id                  BIGSERIAL PRIMARY KEY,
    model_config_id     BIGINT       NOT NULL REFERENCES model_config(id),
    check_time          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    is_healthy          BOOLEAN      NOT NULL,
    latency_ms          INT,
    error_message       TEXT,
    consecutive_failures INT         DEFAULT 0
);

COMMENT ON TABLE model_health IS '模型健康检查记录';

CREATE INDEX idx_health_model ON model_health(model_config_id, check_time DESC);

-- ============================================================
-- 7. 告警规则与告警事件
-- ============================================================

CREATE TABLE alert_rule (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(128) NOT NULL,
    rule_type           VARCHAR(32)  NOT NULL,
    condition           JSONB        NOT NULL,
    notification        JSONB        NOT NULL,
    enabled             BOOLEAN      DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  alert_rule IS '告警规则';
COMMENT ON COLUMN alert_rule.rule_type IS 'BUDGET_EXCEED / ERROR_RATE / LATENCY_SPIKE / MODEL_DOWN / QUOTA_EXHAUST';
COMMENT ON COLUMN alert_rule.condition IS '告警条件: {"threshold":80,"window_minutes":5,"tenant_id":null}';
COMMENT ON COLUMN alert_rule.notification IS '通知配置: {"channels":["email","webhook"],"recipients":["admin@company.com"]}';

CREATE TABLE alert_event (
    id                  BIGSERIAL PRIMARY KEY,
    rule_id             BIGINT       REFERENCES alert_rule(id),
    severity            VARCHAR(16)  NOT NULL,
    message             TEXT         NOT NULL,
    context             JSONB,
    acknowledged        BOOLEAN      DEFAULT FALSE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE  alert_event IS '告警事件记录';
COMMENT ON COLUMN alert_event.severity IS 'INFO / WARNING / CRITICAL';

CREATE INDEX idx_alert_event_rule    ON alert_event(rule_id, created_at DESC);
CREATE INDEX idx_alert_event_unacked ON alert_event(acknowledged, created_at DESC)
    WHERE acknowledged = FALSE;
