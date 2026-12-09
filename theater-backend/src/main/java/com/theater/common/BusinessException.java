package com.theater.common;

import lombok.Getter;

/**
 * 业务异常
 * <p>
 * 业务校验不通过时主动抛出，由 GlobalExceptionHandler 统一转成 Result 返回，
 * 不在 Controller 里写一堆 if-else 返回错误。
 * <p>
 * 码值语义：
 * 400 参数/业务校验不通过（用户改一下就能成功）
 * 403 已登录但没有权限
 * 409 资源状态冲突（座位被抢、余票不足、订单状态已变化）
 */
@Getter
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = Result.BAD_REQUEST;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static BusinessException of(String message) {
        return new BusinessException(message);
    }

    /** 403：已登录但没有权限 */
    public static BusinessException forbidden(String message) {
        return new BusinessException(Result.FORBIDDEN, message);
    }

    /** 401：未登录或 token 失效 */
    public static BusinessException unauthorized(String message) {
        return new BusinessException(Result.UNAUTHORIZED, message);
    }

    /** 409：并发冲突或状态已变化，提示用户刷新重试 */
    public static BusinessException conflict(String message) {
        return new BusinessException(Result.CONFLICT, message);
    }
}
