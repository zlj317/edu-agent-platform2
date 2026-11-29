package com.eduagent.common;

/**
 * 可预期的业务异常，由全局异常处理器转换为统一返回结构。
 *
 * <p>使用场景：表达调用方可自行处理的业务错误（参数校验失败、资源不存在、无权限、配额超限等），
 * 由全局异常处理器统一捕获并映射为 {@code ApiResult}；非预期异常不应使用该类。</p>
 */
public class ApiException extends RuntimeException {

    /** 业务错误码（如 NOT_FOUND、QUOTA_EXCEEDED），供前端/调用方区分错误类型。 */
    private final String code;
    /** 建议返回的 HTTP 状态码，默认 400。 */
    private final int status;

    /**
     * 以 400 状态码构造业务异常。
     *
     * @param code    业务错误码
     * @param message 面向调用方的错误描述
     */
    public ApiException(String code, String message) {
        // 未显式指定状态码时默认按 400（请求错误）处理
        this(code, message, 400);
    }

    /**
     * 构造业务异常。
     *
     * @param code    业务错误码
     * @param message 面向调用方的错误描述
     * @param status  HTTP 状态码
     */
    public ApiException(String code, String message, int status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    /**
     * 获取业务错误码。
     *
     * @return 业务错误码
     */
    public String code() {
        return code;
    }

    /**
     * 获取 HTTP 状态码。
     *
     * @return 建议的 HTTP 状态码
     */
    public int status() {
        return status;
    }

    /**
     * 构造「资源不存在」异常（404）。
     *
     * @param resource 资源名称或标识
     * @return 业务异常
     */
    public static ApiException notFound(String resource) {
        return new ApiException("NOT_FOUND", resource + " 不存在", 404);
    }

    /**
     * 构造「未认证」异常（401）。
     *
     * @param message 提示信息
     * @return 业务异常
     */
    public static ApiException unauthorized(String message) {
        return new ApiException("UNAUTHORIZED", message, 401);
    }

    /**
     * 构造「无权限」异常（403）。
     *
     * @param message 提示信息
     * @return 业务异常
     */
    public static ApiException forbidden(String message) {
        return new ApiException("FORBIDDEN", message, 403);
    }

    /**
     * 构造「配额超限」异常（429）。
     *
     * @param message 提示信息
     * @return 业务异常
     */
    public static ApiException quotaExceeded(String message) {
        return new ApiException("QUOTA_EXCEEDED", message, 429);
    }
}
