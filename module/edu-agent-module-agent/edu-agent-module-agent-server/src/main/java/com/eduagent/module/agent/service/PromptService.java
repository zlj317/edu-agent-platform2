package com.eduagent.module.agent.service;

import com.eduagent.module.agent.controller.admin.vo.PromptDiffRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptOptionRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptSaveVersionReqVO;
import com.eduagent.module.agent.controller.admin.vo.PromptVersionRespVO;

import java.util.List;

/**
 * Prompt 中心服务接口：模板、版本、灰度发布、回滚与版本对比。
 */
public interface PromptService {

    /**
     * 查询 Prompt 列表（不含版本链）。
     *
     * @return Prompt 列表
     */
    List<PromptRespVO> list();

    /**
     * 查询 Prompt 下拉选项。
     *
     * @return 精简选项列表
     */
    List<PromptOptionRespVO> options();

    /**
     * 查询 Prompt 详情（含版本链与灰度配置）。
     *
     * @param id Prompt ID
     * @return Prompt 详情
     */
    PromptRespVO detail(String id);

    /**
     * 保存新草稿版本。
     *
     * @param id       Prompt ID
     * @param req      请求参数
     * @param author   作者
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 新建版本
     */
    PromptVersionRespVO saveVersion(String id, PromptSaveVersionReqVO req, String author,
                                    String tenantId, String actor);

    /**
     * 发布指定版本（支持灰度比例）。
     *
     * @param id          Prompt ID
     * @param version     版本号
     * @param grayPercent 灰度比例
     * @param target      分流策略
     * @param tenantId    租户 ID
     * @param actor       操作人
     * @return 更新后的 Prompt 详情
     */
    PromptRespVO publish(String id, String version, int grayPercent, String target,
                         String tenantId, String actor);

    /**
     * 回滚到指定历史版本。
     *
     * @param id       Prompt ID
     * @param version  目标版本号
     * @param tenantId 租户 ID
     * @param actor    操作人
     * @return 更新后的 Prompt 详情
     */
    PromptRespVO rollback(String id, String version, String tenantId, String actor);

    /**
     * 对比两个版本的行级差异。
     *
     * @param id   Prompt ID
     * @param from 起始版本号
     * @param to   目标版本号
     * @return 差异结果
     */
    PromptDiffRespVO diff(String id, String from, String to);
}
