package com.theater.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果
 * <p>
 * 前端只需要判断 code == 200 就是成功，其他都是异常。
 * 好处：所有接口返回结构一致，前端请求拦截器可以统一处理。
 */
@Data
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int SUCCESS = 200;
    /** 参数/业务校验不通过：客户端能自己修正的错误 */
    public static final int BAD_REQUEST = 400;
    public static final int UNAUTHORIZED = 401;
    public static final int FORBIDDEN = 403;
    /** 资源状态冲突：座位被抢、余票不足、订单状态已变化等 */
    public static final int CONFLICT = 409;
    /** 服务端未预料的异常 */
    public static final int FAIL = 500;

    /** 状态码 */
    private Integer code;
    /** 提示信息 */
    private String message;
    /** 业务数据 */
    private T data;

    private Result(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> success() {
        return new Result<>(SUCCESS, "操作成功", null);
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(SUCCESS, "操作成功", data);
    }

    public static <T> Result<T> success(String message, T data) {
        return new Result<>(SUCCESS, message, data);
    }

    public static <T> Result<T> error(String message) {
        return new Result<>(FAIL, message, null);
    }

    public static <T> Result<T> error(Integer code, String message) {
        return new Result<>(code, message, null);
    }
}
