package com.theater.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.theater.entity.TheaterHall;
import com.theater.vo.HallVO;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 演出厅 Mapper
 */
public interface TheaterHallMapper extends BaseMapper<TheaterHall> {

    /**
     * 后台厅列表：一次带出总座位数和已排场次数
     * <p>
     * 用标量子查询而不是在 Java 里循环查，6 个厅也只发一条 SQL，
     * 和剧目列表避免 N+1 的思路一致。
     */
    @Select("SELECT h.id, h.hall_name, h.row_count, h.col_count, h.description, h.status, " +
            "  (h.row_count * h.col_count) AS total_seats, " +
            "  (SELECT COUNT(*) FROM theater_session s WHERE s.hall_id = h.id) AS session_count " +
            "FROM theater_hall h " +
            "ORDER BY h.id ASC")
    List<HallVO> selectHallList();
}
