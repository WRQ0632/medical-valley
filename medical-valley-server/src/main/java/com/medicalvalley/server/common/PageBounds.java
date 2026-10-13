package com.medicalvalley.server.common;

/**
 * 分页参数边界校验。
 * 所有分页列表入口统一调用：页码从 1 开始，每页 1~500 条；
 * 非法值抛出 IllegalArgumentException，由全局异常处理转为 400。
 */
public final class PageBounds {

    private PageBounds() {
    }

    /**
     * 校验分页参数边界。
     * @param page 页码（最小 1）
     * @param pageSize 每页记录数（1~500）
     * @throws IllegalArgumentException 页码或每页数量越界时抛出
     */
    public static void check(int page, int pageSize) {
        if (page < 1 || page > 100_000 || pageSize < 1 || pageSize > 500) {
            throw new IllegalArgumentException("页码不合法");
        }
    }
}
