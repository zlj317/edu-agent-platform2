package com.eduagent.module.agent.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Prompt 视图 VO，同时服务于列表与详情接口。
 *
 * <p>列表输出 versionCount 且不输出 versions；详情输出 versions 且不输出 versionCount，
 * 通过 NON_NULL 保持与旧版两个接口的 JSON 字段差异。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PromptRespVO(
        /** Prompt ID。 */
        String id,
        /** 模板名称。 */
        String name,
        /** 业务场景。 */
        String scene,
        /** 负责人。 */
        String owner,
        /** 绑定 Agent 名称。 */
        String agentName,
        /** 用途说明。 */
        String description,
        /** 模板状态。 */
        String status,
        /** 当前主版本。 */
        String currentVersion,
        /** 版本链（详情）。 */
        List<PromptVersionRespVO> versions,
        /** 近 30 天调用量。 */
        Integer usage30d,
        /** 引用覆盖率。 */
        Double citationCoverage,
        /** 点踩率。 */
        Double dislikeRate,
        /** 平均 Token。 */
        Integer avgTokens,
        /** 评测得分。 */
        Double evalScore,
        /** 灰度配置。 */
        PromptGrayVO gray,
        /** 更新时间展示串。 */
        String updatedAt,
        /** Nacos 配置键。 */
        String nacosKey,
        /** 热更新间隔（秒）。 */
        Integer hotReloadSeconds,
        /** 版本数量（列表）。 */
        Integer versionCount) {
}
