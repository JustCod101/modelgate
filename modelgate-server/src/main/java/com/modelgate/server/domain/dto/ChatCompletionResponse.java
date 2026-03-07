package com.modelgate.server.domain.dto;

import java.util.List;

/**
 * Chat 对话响应 DTO — 兼容 OpenAI /v1/chat/completions 返回格式
 */
public class ChatCompletionResponse {

    private String id;
    private String object;
    private Long created;
    private String model;

    private List<Choice> choices;

    private Usage usage;

    /**
     * 选项
     */
    public static class Choice {
        private Integer index;
        private Message message;
        /** 结束原因：stop / length / content_filter */
        private String finishReason;

        // TODO: getter/setter
    }

    /**
     * 消息体
     */
    public static class Message {
        private String role;
        private String content;

        // TODO: getter/setter
    }

    /**
     * Token 用量统计
     */
    public static class Usage {
        private Integer promptTokens;
        private Integer completionTokens;
        private Integer totalTokens;

        // TODO: getter/setter
    }

    // TODO: getter/setter
}
