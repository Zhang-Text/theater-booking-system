package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * 创建订单请求（选座下单）
 */
@Data
public class OrderCreateDTO {

    @NotNull(message = "请选择场次")
    private Long sessionId;

    @NotEmpty(message = "请至少选择一个座位")
    @Size(max = 6, message = "单笔订单最多购买 6 张票")
    private List<Long> seatIds;
}
