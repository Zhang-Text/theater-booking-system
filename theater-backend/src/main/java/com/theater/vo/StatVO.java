package com.theater.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 后台控制台统计
 */
@Data
public class StatVO {

    /** 今日订单数 */
    private Integer todayOrders;

    /** 今日销售额 */
    private BigDecimal todayAmount;

    /** 用户总数 */
    private Long totalUsers;

    /** 剧目总数 */
    private Long totalPlays;

    /** 场次总数 */
    private Long totalSessions;

    /** 累计订单数 */
    private Long totalOrders;

    /** 累计销售额 */
    private BigDecimal totalAmount;

    /** 销量 Top5 剧目 */
    private List<Map<String, Object>> topPlays;

    /** 近 7 天销售额趋势 */
    private List<Map<String, Object>> weekSales;
}
