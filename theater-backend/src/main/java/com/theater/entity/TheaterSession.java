package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 演出场次实体
 */
@Data
@TableName("theater_session")
public class TheaterSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long playId;
    private Long hallId;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    /** 票价，按场次定价而不是按剧目定价 */
    private BigDecimal price;

    private Integer totalSeats;
    private Integer soldSeats;

    /** 1售票中 0已结束/停售 */
    private Integer status;

    private LocalDateTime createTime;

    /** 非数据库字段：剧目名称 */
    @TableField(exist = false)
    private String playTitle;

    /** 非数据库字段：剧目分类 */
    @TableField(exist = false)
    private String category;

    /** 非数据库字段：演出厅名称 */
    @TableField(exist = false)
    private String hallName;

    /** 非数据库字段：剩余可售座位数 */
    @TableField(exist = false)
    private Integer remainingSeats;
}
