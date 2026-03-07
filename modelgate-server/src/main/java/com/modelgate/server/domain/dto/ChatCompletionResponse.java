package com.modelgate.server.domain.dto;

import lombok.Data;

import java.util.List;

/**
 * Chat 对话响应 DTO — 兼容 OpenAI /v1/chat/completions 返回格式
 */
@Data
public class ChatCompletionResponse {

    private String id;
    private String object;
    private Long created;
    private String model;
    private List<Choice> choices;
    private Usage usage;

    @Data
    public static class Choice {
        private Integer index;
        private Message message;
        /** 结束原因：stop / length / content_filter */
        private String finishReason;
    }

    @Data
    public static class Message {
        private String role;
        private String content;
    }

    @Data
    public static class Usage {
        private Integer promptTokens;
        private Integer completionTokens;
        private Integer totalTokens;
    }
}
