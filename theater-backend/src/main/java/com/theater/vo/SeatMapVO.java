package com.theater.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 选座页数据
 * <p>
 * 把所有渲染座位图需要的信息一次返回，避免前端多次请求。
 */
@Data
public class SeatMapVO {

    private Long sessionId;
    private Long playId;
    private String playTitle;
    private String category;
    private String hallName;
    private LocalDateTime startTime;
    private BigDecimal price;
    private Integer rowCount;
    private Integer colCount;
    private Integer totalSeats;
    private Integer soldSeats;
    private Integer remainingSeats;

    /** 全部座位，前端按 row/col 排成网格 */
    private List<Seat> seats;

    @Data
    public static class Seat {
        private Long id;
        private Integer row;
        private Integer col;
        private String label;

        /** 0可售 1锁定 2已售 */
        private Integer status;
    }
}
