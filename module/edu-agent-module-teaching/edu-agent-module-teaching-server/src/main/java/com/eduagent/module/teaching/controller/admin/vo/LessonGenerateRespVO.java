package com.eduagent.module.teaching.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 教案生成响应 VO，字段与旧版 {@code /api/v1/lesson/generate} 一致。
 *
 * @param title        教案标题
 * @param template     模板名称
 * @param className    授课班级
 * @param minutes      课时
 * @param course       课程
 * @param topic        教学主题
 * @param focus        教学重点
 * @param generatedAt  生成时间
 * @param objectives   教学目标
 * @param keyPoints    教学重点
 * @param difficulties 教学难点
 * @param phases       课时阶段
 * @param layers       分层任务
 * @param resources    配套资源
 * @param board        板书设计
 * @param homework     作业
 * @param aiNotes      AI 备课提示
 */
public record LessonGenerateRespVO(String title, String template, @JsonProperty("class") String className,
                                   Integer minutes, String course, String topic, String focus,
                                   String generatedAt, List<String> objectives, List<String> keyPoints,
                                   List<String> difficulties, List<Phase> phases, List<Layer> layers,
                                   List<Resource> resources, List<Board> board, List<String> homework,
                                   List<String> aiNotes) {

    /**
     * 课时阶段。
     *
     * @param name       阶段名
     * @param minutes    时长
     * @param activities 活动
     * @param agent      AI 辅助方式
     */
    public record Phase(String name, Integer minutes, List<String> activities, String agent) {
    }

    /**
     * 分层任务。
     *
     * @param level     层级
     * @param title     任务标题
     * @param detail    任务说明
     * @param resources 配套资源
     */
    public record Layer(String level, String title, String detail, List<String> resources) {
    }

    /**
     * 配套资源。
     *
     * @param type  资源类型
     * @param title 资源标题
     * @param meta  资源说明
     */
    public record Resource(String type, String title, String meta) {
    }

    /**
     * 板书。
     *
     * @param title 板书标题
     * @param items 板书条目
     */
    public record Board(String title, List<String> items) {
    }
}
