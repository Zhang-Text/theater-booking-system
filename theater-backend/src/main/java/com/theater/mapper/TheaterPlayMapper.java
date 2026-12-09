package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.theater.entity.TheaterPlay;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 剧目 Mapper
 */
public interface TheaterPlayMapper extends BaseMapper<TheaterPlay> {

    /** 统计某剧目的在售场次数 */
    @Select("SELECT COUNT(*) FROM theater_session WHERE play_id = #{playId} AND status = 1 AND start_time > NOW()")
    Integer countSellingSessions(@Param("playId") Long playId);

    /**
     * 剧目分页查询，一次带出「最近场次时间 / 最低票价 / 在售场次数」
     * <p>
     * 用标量子查询而不是循环里再查一遍，避免 N+1 查询问题：
     * 一页 10 条数据，循环查就是 11 次 SQL，子查询只有 1 次。
     */
    @Select("<script>" +
            "SELECT p.*, " +
            "  (SELECT MIN(s.start_time) FROM theater_session s " +
            "     WHERE s.play_id = p.id AND s.status = 1 AND s.start_time &gt; NOW()) AS nearest_start_time, " +
            "  (SELECT MIN(s.price) FROM theater_session s " +
            "     WHERE s.play_id = p.id AND s.status = 1 AND s.start_time &gt; NOW()) AS min_price, " +
            "  (SELECT COUNT(*) FROM theater_session s " +
            "     WHERE s.play_id = p.id AND s.status = 1 AND s.start_time &gt; NOW()) AS session_count " +
            "FROM theater_play p " +
            "WHERE p.deleted = 0 " +
            "<if test='status != null'> AND p.status = #{status} </if>" +
            "<if test='category != null and category != \"\"'> AND p.category = #{category} </if>" +
            "<if test='keyword != null and keyword != \"\"'> " +
            "   AND (p.title LIKE CONCAT('%', #{keyword}, '%') OR p.director LIKE CONCAT('%', #{keyword}, '%')) " +
            "</if>" +
            "ORDER BY p.status DESC, p.id ASC" +
            "</script>")
    IPage<TheaterPlay> selectPlayPage(IPage<TheaterPlay> page,
                                      @Param("status") Integer status,
                                      @Param("category") String category,
                                      @Param("keyword") String keyword);
}
