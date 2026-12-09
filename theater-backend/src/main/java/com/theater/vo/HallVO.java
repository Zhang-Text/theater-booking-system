package com.theater.vo;

import lombok.Data;

/**
 * 后台演出厅列表项：在实体字段之外补两个展示用字段
 */
@Data
public class HallVO {

    private Long id;
    private String hallName;
    private Integer rowCount;
    private Integer colCount;
    private String description;
    private Integer status;

    /** 总座位数 = 行 × 列，列表里直接显示，省得前端自己算 */
    private Integer totalSeats;

    /** 该厅已排的场次数（含停售），>0 时不允许改行列、也不允许删除 */
    private Integer sessionCount;
}
