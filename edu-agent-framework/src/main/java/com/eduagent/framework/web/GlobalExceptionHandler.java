package com.eduagent.framework.web;

import com.eduagent.common.ApiException;
import com.eduagent.common.ApiResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器：把各类异常统一转换为 {@link ApiResult} 响应结构。
 *
 * <p>返回结构约定：始终返回 {@code {success:false, code, message, data:null}}，
 * 并通过 HTTP 状态码区分异常类型（业务异常用其自带状态码，参数异常 400，其余 500）。</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 日志记录器，用于记录未预期异常堆栈。 */
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理业务异常 {@link ApiException}：沿用异常自带的状态码与业务码。
     *
     * @param e 业务异常
     * @return 对应状态码与错误码的失败响应
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiResult<Void>> handleApi(ApiException e) {
        // 业务异常自带 HTTP 状态与业务错误码，直接映射输出
        return ResponseEntity.status(e.status()).body(ApiResult.fail(e.code(), e.getMessage()));
    }

    /**
     * 处理非法参数异常：统一返回 400 与 BAD_REQUEST 错误码。
     *
     * @param e 非法参数异常
     * @return 400 失败响应
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResult<Void>> handleIllegal(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(ApiResult.fail("BAD_REQUEST", e.getMessage()));
    }

    /**
     * 兜底处理其他未捕获异常：记录错误日志并返回 500，避免泄漏内部细节。
     *
     * @param e 未预期异常
     * @return 500 失败响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> handleOther(Exception e) {
        // 打印完整堆栈便于排查，但对外只返回通用提示
        log.error("Unhandled error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResult.fail("INTERNAL_ERROR", "服务内部错误，请稍后重试"));
    }
}
