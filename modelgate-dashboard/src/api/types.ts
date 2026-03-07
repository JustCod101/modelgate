export interface Tenant {
  id: number;
  name: string;
  description?: string;
  contactEmail?: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
  monthlyBudgetCents: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateTenantDto {
  name: string;
  description?: string;
  contactEmail?: string;
  monthlyBudgetCents?: number;
}

export interface ApiKey {
  id: number;
  tenantId: number;
  keyPrefix: string;
  name?: string;
  permissions: string[];
  rateLimitRpm: number;
  rateLimitTpm: number;
  allowedModels?: string[];
  status: 'ACTIVE' | 'REVOKED';
  expiresAt?: string;
  lastUsedAt?: string;
  createdAt: string;
}

export interface CreateApiKeyDto {
  name?: string;
  permissions?: string[];
  rateLimitRpm?: number;
  rateLimitTpm?: number;
  allowedModels?: string[];
  expiresAt?: string;
}

export interface UsageDaily {
  id: number;
  tenantId: number;
  apiKeyId?: number;
  modelName: string;
  date: string;
  requestCount: number;
  successCount: number;
  errorCount: number;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
  costCents: number;
  avgLatencyMs: number;
  p99LatencyMs: number;
}

export interface ModelConfig {
  id: number;
  providerId: number;
  modelName: string;
  upstreamModel: string;
  modelType: 'CHAT' | 'EMBEDDING' | 'IMAGE' | 'AUDIO';
  inputPricePerMtok: number;
  outputPricePerMtok: number;
  maxContextLength: number;
  maxOutputTokens: number;
  defaultTimeoutMs: number;
  maxConcurrent: number;
  weight: number;
  priority: number;
  tags: string[];
  circuitBreakerEnabled: boolean;
  failureRateThreshold: number;
  slowCallThresholdMs: number;
  status: 'ACTIVE' | 'INACTIVE';
  createdAt: string;
  updatedAt: string;
}

export interface CreateModelConfigDto extends Omit<ModelConfig, 'id' | 'createdAt' | 'updatedAt'> {}

export interface UpdateModelConfigDto extends Partial<CreateModelConfigDto> {
  status?: 'ACTIVE' | 'INACTIVE';
}

export interface RoutingRule {
  id: number;
  name: string;
  description?: string;
  ruleType: 'MODEL_ALIAS' | 'COST_OPTIMIZED' | 'QUALITY_FIRST' | 'AB_TEST' | 'FALLBACK_CHAIN';
  matchCondition: Record<string, any>;
  routeConfig: Record<string, any>;
  priority: number;
  enabled: boolean;
  createdAt: string;
}

export interface CreateRoutingRuleDto extends Omit<RoutingRule, 'id' | 'createdAt'> {}

export interface DashboardOverview {
  totalQps: number;
  totalTokensPerMin: number;
  totalCostTodayCents: number;
  activeTenants: number;
  activeModels: number;
}

export interface DashboardCost {
  date: string;
  costCents: number;
}

export interface ModelHealth {
  id: number;
  modelConfigId: number;
  checkTime: string;
  isHealthy: boolean;
  latencyMs?: number;
  errorMessage?: string;
  consecutiveFailures: number;
}
