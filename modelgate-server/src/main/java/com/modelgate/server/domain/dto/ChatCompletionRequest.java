package com.modelgate.server.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * Chat 对话请求 DTO — 兼容 OpenAI /v1/chat/completions 格式
 */
@Data
public class ChatCompletionRequest {

    /** 请求的模型名 */
    private String model;
    /** 对话消息列表 */
    private List<Message> messages;
    /** 是否流式返回 */
    private Boolean stream;
    /** 温度参数 (0.0 ~ 2.0) */
    private Double temperature;
    /** Top-P 采样 */
    private Double topP;
    /** 最大输出 Token 数 */
    private Integer maxTokens;
    /** 停止词 */
    private List<String> stop;

    @Data
    public static class Message {
        /** 角色：system / user / assistant */
        private String role;
        /** 消息内容 */
        private String content;
    }
}
