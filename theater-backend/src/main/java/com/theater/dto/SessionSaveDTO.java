package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台新增 / 编辑场次
 */
@Data
public class SessionSaveDTO {

    private Long id;

    @NotNull(message = "请选择剧目")
    private Long playId;

    @NotNull(message = "请选择演出厅")
    private Long hallId;

    @NotNull(message = "请选择开演时间")
    private LocalDateTime startTime;

    @NotNull(message = "请填写票价")
    @DecimalMin(value = "0.01", message = "票价必须大于 0")
    private BigDecimal price;

    /** 1售票中 0停售 */
    private Integer status;
}
