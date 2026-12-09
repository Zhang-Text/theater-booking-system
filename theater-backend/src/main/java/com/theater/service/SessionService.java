package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.theater.common.BusinessException;
import com.theater.common.PageResult;
import com.theater.dto.SessionSaveDTO;
import com.theater.entity.*;
import com.theater.mapper.*;
import com.theater.vo.SeatMapVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 场次服务：场次管理 + 座位图 + 开售时生成座位
 */
@Service
@RequiredArgsConstructor
public class SessionService {

    private final TheaterSessionMapper sessionMapper;
    private final TheaterSessionSeatMapper seatMapper;
    private final TheaterPlayMapper playMapper;
    private final TheaterHallMapper hallMapper;
    private final TheaterOrderMapper orderMapper;

    /**
     * 分页查询
     *
     * @param onlyOnSalePlay 前台传 true：只返回「上架且未删除」剧目的场次；
     *                       后台传 false：下架剧目的场次也要能看到，方便排查
     */
    public PageResult<TheaterSession> page(int pageNum, int pageSize, Long playId,
                                           Integer status, Boolean onlyFuture, String keyword,
                                           boolean onlyOnSalePlay) {
        Page<TheaterSession> page = new Page<>(pageNum, pageSize);
        PageResult<TheaterSession> result = PageResult.of(
                sessionMapper.selectSessionPage(page, playId, status, onlyFuture, keyword, onlyOnSalePlay));
        // 计算剩余座位，前端展示「余票 X 张」
        result.getList().forEach(s -> {
            int total = s.getTotalSeats() == null ? 0 : s.getTotalSeats();
            int sold = s.getSoldSeats() == null ? 0 : s.getSoldSeats();
            s.setRemainingSeats(Math.max(total - sold, 0));
        });
        return result;
    }

    public TheaterSession detail(Long id) {
        TheaterSession session = sessionMapper.selectById(id);
        if (session == null) {
            throw new BusinessException("场次不存在");
        }
        TheaterPlay play = playMapper.selectById(session.getPlayId());
        TheaterHall hall = hallMapper.selectById(session.getHallId());
        if (play != null) {
            session.setPlayTitle(play.getTitle());
            session.setCategory(play.getCategory());
        }
        if (hall != null) {
            session.setHallName(hall.getHallName());
        }
        session.setRemainingSeats(Math.max(
                (session.getTotalSeats() == null ? 0 : session.getTotalSeats())
                        - (session.getSoldSeats() == null ? 0 : session.getSoldSeats()), 0));
        return session;
    }

    /**
     * 座位图：一次返回渲染选座页需要的全部数据
     */
    public SeatMapVO seatMap(Long sessionId) {
        TheaterSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            throw new BusinessException("场次不存在");
        }
        TheaterPlay play = playMapper.selectById(session.getPlayId());
        TheaterHall hall = hallMapper.selectById(session.getHallId());
        // 剧目不在了或已下架，选座页直接拦住，而不是让用户选完座位才在下单时报错
        if (play == null || play.getStatus() == null || play.getStatus() != 1) {
            throw new BusinessException("该剧目已下架，暂不可购票");
        }
        List<TheaterSessionSeat> seats = seatMapper.selectBySessionId(sessionId);

        SeatMapVO vo = new SeatMapVO();
        vo.setSessionId(sessionId);
        vo.setPlayId(session.getPlayId());
        vo.setPlayTitle(play == null ? "" : play.getTitle());
        vo.setCategory(play == null ? "" : play.getCategory());
        vo.setHallName(hall == null ? "" : hall.getHallName());
        vo.setStartTime(session.getStartTime());
        vo.setPrice(session.getPrice());
        vo.setRowCount(hall == null ? 0 : hall.getRowCount());
        vo.setColCount(hall == null ? 0 : hall.getColCount());
        vo.setTotalSeats(session.getTotalSeats());
        vo.setSoldSeats(session.getSoldSeats());
        vo.setRemainingSeats(Math.max(
                (session.getTotalSeats() == null ? 0 : session.getTotalSeats())
                        - (session.getSoldSeats() == null ? 0 : session.getSoldSeats()), 0));

        List<SeatMapVO.Seat> seatList = new ArrayList<>(seats.size());
        for (TheaterSessionSeat s : seats) {
            SeatMapVO.Seat seat = new SeatMapVO.Seat();
            seat.setId(s.getId());
            seat.setRow(s.getSeatRow());
            seat.setCol(s.getSeatCol());
            seat.setLabel(s.getSeatLabel());
            seat.setStatus(s.getStatus());
            seatList.add(seat);
        }
        vo.setSeats(seatList);
        return vo;
    }

    /**
     * 新增场次：同时按演出厅的行列数批量生成座位
     * <p>
     * 为什么开售时就生成座位而不是下单时生成？
     * 因为座位图要能显示「哪些已售」，必须有一份实体记录来承载状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public void create(SessionSaveDTO dto) {
        TheaterPlay play = playMapper.selectById(dto.getPlayId());
        if (play == null) {
            throw new BusinessException("剧目不存在");
        }
        TheaterHall hall = hallMapper.selectById(dto.getHallId());
        if (hall == null) {
            throw new BusinessException("演出厅不存在");
        }
        if (hall.getStatus() == null || hall.getStatus() != 1) {
            throw new BusinessException("该演出厅已停用，不能排期");
        }
        if (dto.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("开演时间不能早于当前时间");
        }

        TheaterSession session = new TheaterSession();
        session.setPlayId(dto.getPlayId());
        session.setHallId(dto.getHallId());
        session.setStartTime(dto.getStartTime());
        // 散场时间 = 开演时间 + 剧目时长
        session.setEndTime(dto.getStartTime().plusMinutes(play.getDuration()));
        session.setPrice(dto.getPrice());
        int total = hall.getRowCount() * hall.getColCount();
        session.setTotalSeats(total);
        session.setSoldSeats(0);
        session.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        // 一个厅同一时段只能演一场，否则会出现「厅 1 在 19:00 同时演两场」这种排期事故。
        // 停售场次不占厅，不参与冲突判断。
        if (session.getStatus() == 1) {
            checkHallConflict(dto.getHallId(), session.getStartTime(), session.getEndTime(), null);
        }
        sessionMapper.insert(session);

        // 批量生成座位
        seatMapper.insertBatch(buildSeats(session.getId(), hall));
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(SessionSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("缺少场次ID");
        }
        TheaterSession exists = sessionMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BusinessException("场次不存在");
        }
        if (dto.getStartTime() == null) {
            throw new BusinessException("请选择开演时间");
        }
        if (dto.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException("开演时间不能早于当前时间");
        }

        TheaterPlay play = playMapper.selectById(dto.getPlayId());
        if (play == null) {
            throw new BusinessException("剧目不存在");
        }

        TheaterSession session = new TheaterSession();
        session.setId(dto.getId());
        session.setPlayId(dto.getPlayId());
        session.setHallId(dto.getHallId());
        session.setStartTime(dto.getStartTime());
        session.setEndTime(dto.getStartTime().plusMinutes(play.getDuration()));
        session.setPrice(dto.getPrice());
        session.setStatus(dto.getStatus());

        // 改时间也要查冲突，排除自己这条（否则跟自己比一定冲突）。
        // 只有在售场次才占厅；把一场改成「停售」不应该因为冲突被挡住。
        Integer effectiveStatus = dto.getStatus() == null ? exists.getStatus() : dto.getStatus();
        if (effectiveStatus != null && effectiveStatus == 1) {
            checkHallConflict(dto.getHallId(), session.getStartTime(), session.getEndTime(), dto.getId());
        }

        // 换演出厅是危险操作：座位是按厅的行列数预生成的，
        // 只改 hall_id 不改座位，会出现「总座位数 192 但座位图只有 8×12」的脏数据。
        boolean hallChanged = !exists.getHallId().equals(dto.getHallId());
        if (hallChanged) {
            TheaterHall hall = hallMapper.selectById(dto.getHallId());
            if (hall == null) {
                throw new BusinessException("演出厅不存在");
            }
            if (hall.getStatus() == null || hall.getStatus() != 1) {
                throw new BusinessException("该演出厅已停用，不能排期");
            }
            int unavailable = seatMapper.countUnavailable(dto.getId());
            if (unavailable > 0) {
                throw BusinessException.conflict(
                        "该场次已有 " + unavailable + " 个座位被锁定或售出，不能更换演出厅");
            }
            // 没人占座，可以安全重建座位图
            seatMapper.deleteBySessionId(dto.getId());
            int total = hall.getRowCount() * hall.getColCount();
            seatMapper.insertBatch(buildSeats(dto.getId(), hall));
            session.setTotalSeats(total);
            session.setSoldSeats(0);
        }
        sessionMapper.updateById(session);
    }

    /**
     * 校验同一个演出厅在指定时间段内是否已有其它在售场次
     * <p>
     * 用区间重叠判断（start &lt; other.end 且 end &gt; other.start），
     * 而不是简单的「开演时间相同」—— 一场 19:00-21:30 的戏，
     * 再排一场 20:00 的同样冲突。
     */
    private void checkHallConflict(Long hallId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        Integer conflict = sessionMapper.countHallConflict(hallId, start, end, excludeId);
        if (conflict != null && conflict > 0) {
            DateTimeFormatter hm = DateTimeFormatter.ofPattern("MM-dd HH:mm");
            throw BusinessException.conflict("该演出厅 "
                    + start.format(hm) + " ~ " + end.format(DateTimeFormatter.ofPattern("HH:mm"))
                    + " 已有 " + conflict + " 场排期，请换个时间或演出厅");
        }
    }

    /** 按演出厅的行列数生成整场座位 */
    private List<TheaterSessionSeat> buildSeats(Long sessionId, TheaterHall hall) {
        List<TheaterSessionSeat> seats = new ArrayList<>(hall.getRowCount() * hall.getColCount());
        for (int r = 1; r <= hall.getRowCount(); r++) {
            for (int c = 1; c <= hall.getColCount(); c++) {
                TheaterSessionSeat seat = new TheaterSessionSeat();
                seat.setSessionId(sessionId);
                seat.setSeatRow(r);
                seat.setSeatCol(c);
                seat.setSeatLabel(r + "排" + c + "座");
                seat.setStatus(0);
                seats.add(seat);
            }
        }
        return seats;
    }

    /**
     * 删除场次
     * 只要产生过订单就不允许物理删除，只能改为「停售」，
     * 否则订单会指向一个不存在的场次。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        Long orderCount = orderMapper.selectCount(
                Wrappers.<TheaterOrder>lambdaQuery().eq(TheaterOrder::getSessionId, id));
        if (orderCount != null && orderCount > 0) {
            throw new BusinessException("该场次已有 " + orderCount + " 笔订单，无法删除。如需停止售票请改为停售状态");
        }
        seatMapper.deleteBySessionId(id);
        sessionMapper.deleteById(id);
    }

    /** 演出厅列表，新增场次时下拉选择用 */
    public List<TheaterHall> halls() {
        return hallMapper.selectList(
                Wrappers.<TheaterHall>lambdaQuery().eq(TheaterHall::getStatus, 1));
    }
}
