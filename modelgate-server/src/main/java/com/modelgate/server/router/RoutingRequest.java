package com.modelgate.server.router;

import java.util.List;

/**
 * 路由请求上下文 — 封装路由决策所需的输入信息
 */
public class RoutingRequest {

    /** 用户请求的模型名 */
    private String requestedModel;

    /** 租户 ID */
    private Long tenantId;

    /** API Key ID */
    private Long apiKeyId;

    /** 模型类型：CHAT / EMBEDDING / IMAGE */
    private String modelType;

    /** 请求标签（用于路由规则匹配） */
    private List<String> tags;

    public String getRequestedModel() { return requestedModel; }
    public void setRequestedModel(String requestedModel) { this.requestedModel = requestedModel; }

    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }

    public Long getApiKeyId() { return apiKeyId; }
    public void setApiKeyId(Long apiKeyId) { this.apiKeyId = apiKeyId; }

    public String getModelType() { return modelType; }
    public void setModelType(String modelType) { this.modelType = modelType; }

    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}
