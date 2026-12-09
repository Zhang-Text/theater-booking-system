package com.theater.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import com.theater.annotation.RequirePermission;
import com.theater.common.Result;
import com.theater.service.StatService;
import com.theater.vo.StatVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台统计接口
 */
@RestController
@RequestMapping("/admin/stat")
@RequiredArgsConstructor
@Tag(name = "统计看板", description = "后台首页统计概览")
public class StatController {

    private final StatService statService;

    @GetMapping("/overview")
    @RequirePermission("stat:view")
    public Result<StatVO> overview() {
        return Result.success(statService.overview());
    }
}
