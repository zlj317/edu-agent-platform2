package com.eduagent.common;

import java.util.List;

/**
 * 分页结果。游标分页由各仓储实现，控制台统一使用页码分页。
 *
 * <p>使用场景：控制台/管理端列表接口统一返回结构，携带当前页数据与总数以便渲染分页控件。</p>
 *
 * @param list  当前页数据
 * @param total 满足条件的总记录数
 * @param page  当前页码，从 1 开始
 * @param size  每页条数
 * @param <T>   元素类型
 */
public record PageResult<T>(List<T> list, long total, int page, int size) {

    /**
     * 构造分页结果。
     *
     * @param list  当前页数据
     * @param total 总记录数
     * @param page  当前页码（从 1 开始）
     * @param size  每页条数
     * @param <T>   元素类型
     * @return 分页结果实例
     */
    public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
        return new PageResult<>(list, total, page, size);
    }
}
