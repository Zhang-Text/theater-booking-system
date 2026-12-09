package com.theater.common;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分页结果封装
 * 直接对接 MyBatis-Plus 的 IPage，前端拿到 total + list 即可渲染表格分页
 */
@Data
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    private Long total;
    /** 当前页数据 */
    private List<T> list;
    /** 当前页码 */
    private Long pageNum;
    /** 每页条数 */
    private Long pageSize;

    public PageResult() {
    }

    public PageResult(Long total, List<T> list, Long pageNum, Long pageSize) {
        this.total = total;
        this.list = list;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(com.baomidou.mybatisplus.core.metadata.IPage<T> page) {
        return new PageResult<>(page.getTotal(), page.getRecords(), page.getCurrent(), page.getSize());
    }
}
