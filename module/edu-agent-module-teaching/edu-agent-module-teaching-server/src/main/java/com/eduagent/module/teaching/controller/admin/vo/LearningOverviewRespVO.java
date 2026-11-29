package com.eduagent.module.teaching.controller.admin.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 学情诊断总览响应 VO。
 *
 * <p>字段与旧版 {@code /api/v1/learning/overview} 返回的 JSON 完全一致；
 * 所有统计值（KPI、班级掌握度、热力图、趋势、预警、知识图谱）均由数据库实时聚合。</p>
 */
public record LearningOverviewRespVO(
        /** KPI 卡片。 */
        List<Kpi> kpis,
        /** 班级学情列表。 */
        List<ClassStat> classes,
        /** 知识点热力图。 */
        Heatmap heatmap,
        /** 知识点掌握度列表。 */
        List<KnowledgeStat> knowledge,
        /** 掌握度趋势。 */
        Trend trend,
        /** 预警学员。 */
        List<RiskStudent> atRisk,
        /** 教学洞察。 */
        List<Insight> insights,
        /** 知识图谱。 */
        Graph graph) {

    /**
     * KPI 卡片。
     *
     * @param label 指标名
     * @param value 展示值
     * @param unit  单位
     * @param delta 环比说明
     * @param tone  颜色语义
     */
    public record Kpi(String label, String value, String unit, String delta, String tone) {
    }

    /**
     * 班级学情。
     *
     * @param name     班级名
     * @param grade    年级
     * @param students 人数
     * @param mastery  平均掌握度
     * @param trend    环比百分点
     * @param risk     预警人数
     */
    public record ClassStat(String name, String grade, Integer students, Double mastery, Double trend, Integer risk) {
    }

    /**
     * 热力图。
     *
     * @param cols 知识点列
     * @param rows 班级行
     */
    public record Heatmap(List<String> cols, List<HeatRow> rows) {
    }

    /**
     * 热力图行。
     *
     * @param className 班级名
     * @param values    各知识点掌握度
     */
    public record HeatRow(@JsonProperty("class") String className, List<Integer> values) {
    }

    /**
     * 知识点掌握度。
     *
     * @param name    知识点名
     * @param mastery 掌握度
     * @param delta   环比百分点
     */
    public record KnowledgeStat(String name, Integer mastery, Double delta) {
    }

    /**
     * 掌握度趋势。
     *
     * @param dates   周标签
     * @param mastery 实际掌握度
     * @param target  目标线（85 分）
     */
    public record Trend(List<String> dates, List<Double> mastery, List<Integer> target) {
    }

    /**
     * 预警学员。
     *
     * @param name       姓名
     * @param className  班级
     * @param mastery    掌握度
     * @param risk       风险等级
     * @param reason     预警原因
     * @param lastActive 最近活跃
     */
    public record RiskStudent(String name, @JsonProperty("class") String className, Integer mastery,
                              String risk, String reason, String lastActive) {
    }

    /**
     * 教学洞察。
     *
     * @param title  洞察标题
     * @param detail 数据依据
     * @param action 建议动作
     */
    public record Insight(String title, String detail, String action) {
    }

    /**
     * 知识图谱。
     *
     * @param nodes 节点
     * @param edges 边
     */
    public record Graph(List<GraphNode> nodes, List<GraphEdge> edges) {
    }

    /**
     * 图谱节点。
     *
     * @param id   节点 ID
     * @param name 节点名
     * @param type 节点类型
     * @param x    横坐标
     * @param y    纵坐标
     */
    public record GraphNode(String id, String name, String type, Double x, Double y) {
    }

    /**
     * 图谱边。
     *
     * @param source 起点
     * @param target 终点
     * @param label  关系标签
     */
    public record GraphEdge(String source, String target, String label) {
    }
}
