package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 退票申请
 * <p>
 * 原因选填：填了会写进退款流水，方便后台统计「为什么退」，
 * 但不强制 —— 强制填反而会让用户随便敲两个字，数据更没意义。
 */
@Data
public class RefundApplyDTO {

    @Size(max = 200, message = "退票原因不能超过 200 个字符")
    private String reason;
}
