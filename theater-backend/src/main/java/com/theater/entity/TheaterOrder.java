package com.theater.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体（含反范式快照）
 * <p>
 * 订单是交易凭证，必须保留「下单那一刻」的信息。
 * 所以 play_title / hall_name / session_time / seat_labels / unit_price
 * 这些字段是下单时抄过来的，之后剧目改名、改价都不会影响历史订单。
 */
@Data
@TableName("theater_order")
public class TheaterOrder {

    public static final int STATUS_UNPAID = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_CANCELLED = 2;
    public static final int STATUS_FINISHED = 3;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;
    private Long userId;
    private Long sessionId;

    // ------- 快照字段：只写不更新 -------
    private String playTitle;
    private String hallName;
    private LocalDateTime sessionTime;
    private String seatLabels;
    private BigDecimal unitPrice;
    private Integer quantity;
    // ------- 快照字段结束 -------

    private BigDecimal totalAmount;
    private BigDecimal payAmount;

    /** 0待支付 1已支付 2已取消 3已完成 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime expireTime;
    private LocalDateTime payTime;
    private LocalDateTime cancelTime;

    /** 非数据库字段：下单人用户名 */
    @TableField(exist = false)
    private String username;

    /** 非数据库字段：下单人昵称 */
    @TableField(exist = false)
    private String nickname;

    /**
     * 非数据库字段：退款记录
     * 只在订单详情里填充（单条查询），列表页不填，避免 N+1
     */
    @TableField(exist = false)
    private TheaterRefund refund;
}
