package com.modelgate.server.router;

import lombok.Data;

import java.util.List;

/**
 * 路由请求上下文 — 封装路由决策所需的输入信息
 */
@Data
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
}
