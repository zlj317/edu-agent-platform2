package com.eduagent.module.govern.service;

import java.util.List;
import java.util.Map;

/**
 * 评测中心服务：数据集、运行、门禁榜单与真实指标评测。
 */
public interface EvalService {

    /**
     * 查询评测数据集。
     *
     * @return 数据集列表
     */
    List<Map<String, Object>> datasets();

    /**
     * 查询评测运行列表（不含用例明细）。
     *
     * @return 运行列表
     */
    List<Map<String, Object>> runs();

    /**
     * 查询运行详情（含用例）。
     *
     * @param id 运行 ID
     * @return 运行详情
     */
    Map<String, Object> runDetail(String id);

    /**
     * 发起一次评测，使用真实运行时指标计算得分并持久化。
     *
     * @param body     请求体
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建的运行结果
     */
    Map<String, Object> createRun(Map<String, Object> body, String tenantId, String actor);

    /**
     * 查询发布门禁榜单。
     *
     * @return 榜单与门禁统计
     */
    Map<String, Object> leaderboard();

    /**
     * 查询发起评测的选项。
     *
     * @return 数据集 / 模型 / Prompt 选项
     */
    Map<String, Object> options();
}
