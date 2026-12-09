package com.theater.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.theater.common.BusinessException;
import com.theater.common.PageResult;
import com.theater.entity.TheaterPlay;
import com.theater.entity.TheaterSession;
import com.theater.mapper.TheaterPlayMapper;
import com.theater.mapper.TheaterSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 剧目服务
 */
@Service
@RequiredArgsConstructor
public class PlayService {

    private final TheaterPlayMapper playMapper;
    private final TheaterSessionMapper sessionMapper;

    /** 分页查询：status 为 null 表示前后台通用（前台会显式传 1 只看上架剧目） */
    public PageResult<TheaterPlay> page(int pageNum, int pageSize, Integer status, String category, String keyword) {
        Page<TheaterPlay> page = new Page<>(pageNum, pageSize);
        return PageResult.of(playMapper.selectPlayPage(page, status,
                StringUtils.hasText(category) ? category : null,
                StringUtils.hasText(keyword) ? keyword.trim() : null));
    }

    public TheaterPlay detail(Long id) {
        TheaterPlay play = playMapper.selectById(id);
        if (play == null) {
            throw new BusinessException("剧目不存在或已下架");
        }
        // 补充在售场次信息，详情页要展示
        Integer count = playMapper.countSellingSessions(id);
        play.setSessionCount(count == null ? 0 : count);
        return play;
    }

    public void create(TheaterPlay play) {
        validate(play);
        play.setId(null);
        if (play.getStatus() == null) {
            play.setStatus(1);
        }
        playMapper.insert(play);
    }

    public void update(TheaterPlay play) {
        if (play.getId() == null) {
            throw new BusinessException("缺少剧目ID");
        }
        validate(play);
        TheaterPlay exists = playMapper.selectById(play.getId());
        if (exists == null) {
            throw new BusinessException("剧目不存在");
        }
        playMapper.updateById(play);
    }

    /**
     * 删除剧目（逻辑删除）
     * 删除前必须检查是否还有在售场次 —— 否则会留下「孤儿场次」，
     * 前台按 playId 查不到剧目，出现空指针或脏数据。
     */
    public void remove(Long id) {
        Long sessionCount = sessionMapper.selectCount(
                Wrappers.<TheaterSession>lambdaQuery()
                        .eq(TheaterSession::getPlayId, id)
                        .eq(TheaterSession::getStatus, 1));
        if (sessionCount != null && sessionCount > 0) {
            throw new BusinessException("该剧目还有 " + sessionCount + " 个在售场次，请先停售场次再删除");
        }
        playMapper.deleteById(id);
    }

    private void validate(TheaterPlay play) {
        if (!StringUtils.hasText(play.getTitle())) {
            throw new BusinessException("剧目标题不能为空");
        }
        if (!StringUtils.hasText(play.getCategory())) {
            throw new BusinessException("剧目分类不能为空");
        }
        if (play.getDuration() == null || play.getDuration() <= 0) {
            throw new BusinessException("演出时长必须大于 0 分钟");
        }
    }
}
