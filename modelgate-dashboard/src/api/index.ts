import axios from 'axios';
import type {
  Tenant,
  CreateTenantDto,
  ApiKey,
  CreateApiKeyDto,
  UsageDaily,
  ModelConfig,
  CreateModelConfigDto,
  UpdateModelConfigDto,
  RoutingRule,
  CreateRoutingRuleDto,
  DashboardOverview,
  DashboardCost,
  ModelHealth
} from './types';

// Assuming the API gateway forwards these routes to the management service
const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  timeout: 10000,
});

apiClient.interceptors.request.use((config) => {
  // We can attach admin authorization tokens here if needed
  const token = localStorage.getItem('admin_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response.data,
  (error) => Promise.reject(error)
);

export const AdminApi = {
  // ==========================================
  // Tenants & API Keys
  // ==========================================
  
  /** 创建租户 */
  createTenant: (data: CreateTenantDto): Promise<Tenant> => {
    return apiClient.post('/admin/tenants', data);
  },

  /** 创建 API Key */
  createApiKey: (tenantId: number, data: CreateApiKeyDto): Promise<{ apiKey: string; keyDetails: ApiKey }> => {
    return apiClient.post(`/admin/tenants/${tenantId}/keys`, data);
  },

  /** 查看用量统计 */
  getTenantUsage: (tenantId: number, params?: { startDate?: string; endDate?: string }): Promise<UsageDaily[]> => {
    return apiClient.get(`/admin/tenants/${tenantId}/usage`, { params });
  },

  // ==========================================
  // Models
  // ==========================================

  /** 添加模型配置 */
  createModelConfig: (data: CreateModelConfigDto): Promise<ModelConfig> => {
    return apiClient.post('/admin/models', data);
  },

  /** 更新模型配置 */
  updateModelConfig: (modelId: number, data: UpdateModelConfigDto): Promise<ModelConfig> => {
    return apiClient.put(`/admin/models/${modelId}`, data);
  },

  // ==========================================
  // Routing Rules
  // ==========================================

  /** 创建路由规则 */
  createRoutingRule: (data: CreateRoutingRuleDto): Promise<RoutingRule> => {
    return apiClient.post('/admin/routing-rules', data);
  },

  // ==========================================
  // Dashboard & Global Analytics
  // ==========================================

  /** 全局概览数据 */
  getDashboardOverview: (): Promise<DashboardOverview> => {
    return apiClient.get('/admin/dashboard/overview');
  },

  /** 成本分析 */
  getDashboardCosts: (params?: { startDate?: string; endDate?: string }): Promise<DashboardCost[]> => {
    return apiClient.get('/admin/dashboard/costs', { params });
  },

  // ==========================================
  // System Health & Monitoring
  // ==========================================

  /** 各模型健康状态 */
  getModelHealthStatuses: (): Promise<Record<string, ModelHealth>> => {
    return apiClient.get('/admin/health');
  },

  /** Prometheus 指标 (Typically accessed directly by Prometheus, but exposed here if needed) */
  getPrometheusMetrics: (): Promise<string> => {
    return apiClient.get('/actuator/prometheus');
  }
};
