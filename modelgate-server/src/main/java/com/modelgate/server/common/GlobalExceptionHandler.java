package com.modelgate.server.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器 — 统一错误响应格式（兼容 OpenAI 错误格式）
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // TODO: 处理 NoAvailableModelException → 503
    // TODO: 处理 UpstreamTimeoutException → 504
    // TODO: 处理 RateLimitExceededException → 429
    // TODO: 处理 AuthenticationException → 401
    // TODO: 处理通用异常 → 500，返回 OpenAI 兼容的 error JSON

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        log.error("未捕获异常", e);
        return Result.error(500, "Internal server error");
    }
}
