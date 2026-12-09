package com.theater.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 剧目实体
 */
@Data
@TableName("theater_play")
public class TheaterPlay {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    private String category;
    private String director;
    private String actors;

    /** 时长（分钟） */
    private Integer duration;

    private String poster;
    private String description;

    /** 1上架 0下架 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;

    /** 非数据库字段：最近一场的开演时间，用于前台列表展示 */
    @TableField(exist = false)
    private LocalDateTime nearestStartTime;

    /** 非数据库字段：最低票价 */
    @TableField(exist = false)
    private java.math.BigDecimal minPrice;

    /** 非数据库字段：在售场次数量 */
    @TableField(exist = false)
    private Integer sessionCount;
}
