package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

import java.time.LocalDate;

/**
 * 掌握度周快照数据对象，对应表 {@code mastery_record}。
 *
 * <p>每条记录表示“某周 × 某班级 × 某知识点”的平均掌握度；
 * 班级掌握度、知识点掌握度、环比趋势与热力图均由本表实时聚合，不读取固定值。</p>
 */
@TableName("mastery_record")
public class MasteryRecordDO extends BaseDO {

    /** 快照 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 周标签（展示用，如 10-06）。 */
    private String weekLabel;

    /** 周起始日期，用于排序。 */
    private LocalDate weekStart;

    /** 周序号，从 1 开始。 */
    private Integer weekIndex;

    /** 班级 ID。 */
    private String classId;

    /** 班级名称（冗余）。 */
    private String className;

    /** 知识点 ID。 */
    private String knowledgePointId;

    /** 知识点名称（冗余）。 */
    private String knowledgePointName;

    /** 平均掌握度（百分制）。 */
    private Double mastery;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getWeekLabel() { return weekLabel; }

    public void setWeekLabel(String weekLabel) { this.weekLabel = weekLabel; }

    public LocalDate getWeekStart() { return weekStart; }

    public void setWeekStart(LocalDate weekStart) { this.weekStart = weekStart; }

    public Integer getWeekIndex() { return weekIndex; }

    public void setWeekIndex(Integer weekIndex) { this.weekIndex = weekIndex; }

    public String getClassId() { return classId; }

    public void setClassId(String classId) { this.classId = classId; }

    public String getClassName() { return className; }

    public void setClassName(String className) { this.className = className; }

    public String getKnowledgePointId() { return knowledgePointId; }

    public void setKnowledgePointId(String knowledgePointId) { this.knowledgePointId = knowledgePointId; }

    public String getKnowledgePointName() { return knowledgePointName; }

    public void setKnowledgePointName(String knowledgePointName) { this.knowledgePointName = knowledgePointName; }

    public Double getMastery() { return mastery; }

    public void setMastery(Double mastery) { this.mastery = mastery; }
}
