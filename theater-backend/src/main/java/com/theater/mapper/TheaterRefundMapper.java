package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.theater.entity.TheaterRefund;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 退款记录 Mapper
 */
public interface TheaterRefundMapper extends BaseMapper<TheaterRefund> {

    /**
     * 后台退款记录分页
     * <p>
     * 用 LEFT JOIN 而不是 N+1 去查用户和剧目：
     * 一页 10 条就是 21 次查询，数据量一上来页面立刻变慢。
     */
    @Select("<script>" +
            "SELECT r.*, u.username AS username, u.nickname AS nickname, " +
            "       o.play_title AS play_title, o.session_time AS session_time " +
            "FROM theater_refund r " +
            "LEFT JOIN sys_user u ON u.id = r.user_id " +
            "LEFT JOIN theater_order o ON o.id = r.order_id " +
            "<where>" +
            "  <if test='keyword != null and keyword != \"\"'> " +
            "    AND (r.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "         OR r.refund_no LIKE CONCAT('%', #{keyword}, '%') " +
            "         OR o.play_title LIKE CONCAT('%', #{keyword}, '%') " +
            "         OR u.username LIKE CONCAT('%', #{keyword}, '%')) " +
            "  </if>" +
            "  <if test='refundType != null'> AND r.refund_type = #{refundType} </if>" +
            "</where>" +
            "ORDER BY r.id DESC" +
            "</script>")
    IPage<TheaterRefund> selectRefundPage(IPage<TheaterRefund> page,
                                          @Param("keyword") String keyword,
                                          @Param("refundType") Integer refundType);

    /** 按订单ID查退款记录，订单详情里带出来展示 */
    @Select("SELECT * FROM theater_refund WHERE order_id = #{orderId} LIMIT 1")
    TheaterRefund selectByOrderId(@Param("orderId") Long orderId);

    /** 统计退款总额（后台看板可用） */
    @Select("SELECT IFNULL(SUM(amount), 0) FROM theater_refund WHERE status = 1")
    java.math.BigDecimal sumRefundAmount();
}
