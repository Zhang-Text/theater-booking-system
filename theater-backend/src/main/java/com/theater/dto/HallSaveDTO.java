package com.theater.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 后台新增 / 编辑演出厅
 * <p>
 * 行列数上限压到 30 / 40，一是防止手抖多打一个 0 生成上万座位，
 * 二是座位图是按 行×列 渲染的，太大会把前端 DOM 撑爆。
 */
@Data
public class HallSaveDTO {

    private Long id;

    @NotBlank(message = "请填写演出厅名称")
    @Size(max = 50, message = "演出厅名称不能超过 50 个字")
    private String hallName;

    @NotNull(message = "请填写座位行数")
    @Min(value = 1, message = "座位行数至少为 1")
    @Max(value = 30, message = "座位行数不能超过 30")
    private Integer rowCount;

    @NotNull(message = "请填写座位列数")
    @Min(value = 1, message = "座位列数至少为 1")
    @Max(value = 40, message = "座位列数不能超过 40")
    private Integer colCount;

    @Size(max = 200, message = "备注不能超过 200 个字")
    private String description;

    /** 1 启用 0 停用 */
    private Integer status;
}
