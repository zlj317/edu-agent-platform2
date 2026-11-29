package com.eduagent.module.agent.controller.admin.vo;

import java.util.List;

/**
 * Prompt 版本对比视图 VO，字段与旧版 diff JSON 完全一致。
 *
 * @param promptId Prompt ID
 * @param from     起始版本号
 * @param to       目标版本号
 * @param lines    行级差异列表
 * @param summary  差异汇总
 */
public record PromptDiffRespVO(String promptId, String from, String to, List<Line> lines, Summary summary) {

    /**
     * 单行差异。
     *
     * @param type    行类型：same / add / del
     * @param text    行文本
     * @param leftNo  原版本行号，新增行为 null
     * @param rightNo 目标版本行号，删除行为 null
     */
    public record Line(String type, String text, Integer leftNo, Integer rightNo) {
    }

    /**
     * 差异汇总。
     *
     * @param added    新增行数
     * @param removed  删除行数
     * @param evalDelta 评测得分差值
     */
    public record Summary(Integer added, Integer removed, Double evalDelta) {
    }
}
