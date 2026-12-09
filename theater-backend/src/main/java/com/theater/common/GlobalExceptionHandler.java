package com.theater.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 全局异常处理器
 * <p>
 * 作用：把各种异常统一转换成 { code, message, data } 结构，
 * 前端永远只需要处理一种响应格式。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：主动抛出的，属于可预期错误 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        // 409 是正常的并发结果（抢座失败），用 warn 级别足够；其他业务错误同理
        log.warn("业务异常 code={} msg={}", e.getCode(), e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /** @Valid 校验失败：取第一条提示返回即可 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValid(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = fieldError == null ? "参数校验失败" : fieldError.getDefaultMessage();
        return Result.error(Result.BAD_REQUEST, msg);
    }

    /**
     * 唯一索引冲突
     * <p>
     * 最常见的两处：注册时用户名已存在（含逻辑删除留下的同名记录）、
     * 极端并发下订单号撞号。这类错误必须给出可读提示，
     * 不能让用户看到「系统繁忙」。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一索引冲突: {}", e.getMessage());
        return Result.error(Result.CONFLICT, "数据已存在，请勿重复提交");
    }

    /** 请求体 JSON 格式错误、参数类型不匹配、缺少必填参数 —— 都是客户端问题，统一 400 */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public Result<Void> handleBadRequest(Exception e) {
        log.warn("请求参数不合法: {}", e.getMessage());
        return Result.error(Result.BAD_REQUEST, "请求参数格式不正确");
    }

    /** 兜底：未预料到的异常，打印完整堆栈便于排查，但不把内部细节返回给前端 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.error("系统繁忙，请稍后再试");
    }
}
