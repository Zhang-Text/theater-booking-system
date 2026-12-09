package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.theater.common.BusinessException;
import com.theater.dto.HallSaveDTO;
import com.theater.entity.TheaterHall;
import com.theater.entity.TheaterSession;
import com.theater.mapper.TheaterHallMapper;
import com.theater.mapper.TheaterSessionMapper;
import com.theater.vo.HallVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 演出厅服务
 * <p>
 * 三条业务约束，都是为了避免数据不一致：
 * <p>
 * 1) 厅名不能重复 —— 后台选厅时只显示名字，重名必然选错；
 * 2) 已经排过场次的厅，不允许再改行列数 —— 历史场次的座位是按当时的行列预生成的，
 *    改了行列，座位图表头是新的、座位是旧的，直接错位；
 * 3) 有场次的厅不能删 —— 否则场次指向一个不存在的厅，前台「XX 厅」变成空。
 */
@Service
@RequiredArgsConstructor
public class HallService {

    private final TheaterHallMapper hallMapper;
    private final TheaterSessionMapper sessionMapper;

    /** 后台列表：含停用厅，带总座位数与场次数 */
    public List<HallVO> list() {
        return hallMapper.selectHallList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void create(HallSaveDTO dto) {
        checkNameUnique(dto.getHallName().trim(), null);

        TheaterHall hall = new TheaterHall();
        hall.setHallName(dto.getHallName().trim());
        hall.setRowCount(dto.getRowCount());
        hall.setColCount(dto.getColCount());
        hall.setDescription(dto.getDescription());
        hall.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        hallMapper.insert(hall);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(HallSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("缺少演出厅ID");
        }
        TheaterHall exists = hallMapper.selectById(dto.getId());
        if (exists == null) {
            throw new BusinessException("演出厅不存在");
        }
        checkNameUnique(dto.getHallName().trim(), dto.getId());

        // 行列变了才需要拦住；只改名字、备注、状态是安全的
        boolean sizeChanged = !exists.getRowCount().equals(dto.getRowCount())
                || !exists.getColCount().equals(dto.getColCount());
        if (sizeChanged) {
            Long sessionCount = sessionMapper.selectCount(
                    Wrappers.<TheaterSession>lambdaQuery().eq(TheaterSession::getHallId, dto.getId()));
            if (sessionCount != null && sessionCount > 0) {
                throw BusinessException.conflict(
                        "该厅已排过 " + sessionCount + " 个场次，座位行列数不能再改；如需调整请新建一个演出厅");
            }
        }

        TheaterHall hall = new TheaterHall();
        hall.setId(dto.getId());
        hall.setHallName(dto.getHallName().trim());
        hall.setRowCount(dto.getRowCount());
        hall.setColCount(dto.getColCount());
        hall.setDescription(dto.getDescription());
        hall.setStatus(dto.getStatus());
        hallMapper.updateById(hall);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        TheaterHall exists = hallMapper.selectById(id);
        if (exists == null) {
            throw new BusinessException("演出厅不存在");
        }
        Long sessionCount = sessionMapper.selectCount(
                Wrappers.<TheaterSession>lambdaQuery().eq(TheaterSession::getHallId, id));
        if (sessionCount != null && sessionCount > 0) {
            throw BusinessException.conflict(
                    "该厅还有 " + sessionCount + " 个场次，无法删除；如果不再使用请改为「停用」");
        }
        hallMapper.deleteById(id);
    }

    private void checkNameUnique(String hallName, Long excludeId) {
        if (!StringUtils.hasText(hallName)) {
            throw new BusinessException("请填写演出厅名称");
        }
        Long count = hallMapper.selectCount(Wrappers.<TheaterHall>lambdaQuery()
                .eq(TheaterHall::getHallName, hallName)
                .ne(excludeId != null, TheaterHall::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("演出厅名称「" + hallName + "」已存在");
        }
    }
}
