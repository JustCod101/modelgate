package com.modelgate.server.common;

/**
 * 无可用模型异常 — 所有候选模型均不健康或不可用时抛出
 */
public class NoAvailableModelException extends RuntimeException {

    public NoAvailableModelException(String message) {
        super(message);
    }
}
