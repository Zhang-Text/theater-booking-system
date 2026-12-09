package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 演出厅实体
 */
@Data
@TableName("theater_hall")
public class TheaterHall {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String hallName;

    /** 座位行数 */
    private Integer rowCount;

    /** 座位列数 */
    private Integer colCount;

    private String description;
    private Integer status;
}
