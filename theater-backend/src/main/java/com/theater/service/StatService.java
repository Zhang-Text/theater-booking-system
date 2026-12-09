package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.theater.entity.TheaterOrder;
import com.theater.entity.TheaterPlay;
import com.theater.entity.TheaterSession;
import com.theater.entity.SysUser;
import com.theater.mapper.SysUserMapper;
import com.theater.mapper.TheaterOrderMapper;
import com.theater.mapper.TheaterPlayMapper;
import com.theater.mapper.TheaterSessionMapper;
import com.theater.vo.StatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 后台控制台统计
 */
@Service
@RequiredArgsConstructor
public class StatService {

    private final TheaterOrderMapper orderMapper;
    private final TheaterPlayMapper playMapper;
    private final TheaterSessionMapper sessionMapper;
    private final SysUserMapper userMapper;

    public StatVO overview() {
        StatVO vo = new StatVO();
        vo.setTodayOrders(orderMapper.countTodayOrders());
        vo.setTodayAmount(orderMapper.sumTodayAmount());

        vo.setTotalUsers(userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()));
        vo.setTotalPlays(playMapper.selectCount(Wrappers.<TheaterPlay>lambdaQuery()));
        vo.setTotalSessions(sessionMapper.selectCount(Wrappers.<TheaterSession>lambdaQuery()));
        vo.setTotalOrders(orderMapper.selectCount(Wrappers.<TheaterOrder>lambdaQuery()));

        // 累计销售额
        List<TheaterOrder> paid = orderMapper.selectList(
                Wrappers.<TheaterOrder>lambdaQuery().in(TheaterOrder::getStatus, 1, 3));
        BigDecimal total = paid.stream()
                .map(o -> o.getPayAmount() == null ? BigDecimal.ZERO : o.getPayAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalAmount(total);

        vo.setTopPlays(orderMapper.selectTopPlays());
        vo.setWeekSales(orderMapper.selectWeekSales());
        return vo;
    }

    /** 近 7 天销售额，用于首页折线图 */
    public List<Map<String, Object>> weekSales() {
        return orderMapper.selectWeekSales();
    }
}
