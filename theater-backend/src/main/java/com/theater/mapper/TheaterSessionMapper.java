package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.theater.entity.TheaterSession;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 场次 Mapper
 */
public interface TheaterSessionMapper extends BaseMapper<TheaterSession> {

    /**
     * 增加已售座位数 —— 第二层防超卖
     * <p>
     * 关键在 WHERE 里带上 sold_seats + #{count} <= total_seats，
     * 把「判断够不够」和「扣减」合成一条原子 SQL，
     * 避免先 SELECT 再 UPDATE 中间被其他事务插队。
     *
     * @return 影响行数，1 表示扣减成功，0 表示余票不足
     */
    @Update("UPDATE theater_session SET sold_seats = sold_seats + #{count} " +
            "WHERE id = #{sessionId} AND sold_seats + #{count} <= total_seats AND status = 1")
    int increaseSoldSeats(@Param("sessionId") Long sessionId, @Param("count") int count);

    /** 取消订单 / 退票时归还座位数，防止扣成负数 */
    @Update("UPDATE theater_session SET sold_seats = sold_seats - #{count} " +
            "WHERE id = #{sessionId} AND sold_seats >= #{count}")
    int decreaseSoldSeats(@Param("sessionId") Long sessionId, @Param("count") int count);

    /**
     * 场次分页查询，关联出剧目名与演出厅名
     * 注意：分页插件要求第一个参数是 IPage，否则不会自动拼 LIMIT
     */
    @Select("<script>" +
            "SELECT s.*, p.title AS play_title, p.category AS category, h.hall_name AS hall_name " +
            "FROM theater_session s " +
            "JOIN theater_play p ON p.id = s.play_id " +
            "JOIN theater_hall h ON h.id = s.hall_id " +
            "<where>" +
            "  <if test='playId != null'> AND s.play_id = #{playId} </if>" +
            "  <if test='status != null'> AND s.status = #{status} </if>" +
            "  <if test='onlyFuture != null and onlyFuture'> AND s.start_time &gt; NOW() </if>" +
            "  <if test='keyword != null and keyword != \"\"'> AND p.title LIKE CONCAT('%', #{keyword}, '%') </if>" +
            "</where>" +
            "ORDER BY s.start_time ASC" +
            "</script>")
    IPage<TheaterSession> selectSessionPage(IPage<TheaterSession> page,
                                            @Param("playId") Long playId,
                                            @Param("status") Integer status,
                                            @Param("onlyFuture") Boolean onlyFuture,
                                            @Param("keyword") String keyword);
}
