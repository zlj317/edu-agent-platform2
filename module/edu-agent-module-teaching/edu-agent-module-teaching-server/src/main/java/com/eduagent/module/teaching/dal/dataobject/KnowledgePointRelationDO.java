package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 知识点关系数据对象，对应表 {@code knowledge_point_relation}。
 *
 * <p>关系标签与旧版知识图谱一致：包含 / 前置 / 关联 / 约束。</p>
 */
@TableName("knowledge_point_relation")
public class KnowledgePointRelationDO extends BaseDO {

    /** 关系 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 起点知识点 ID。 */
    private String sourceId;

    /** 终点知识点 ID。 */
    private String targetId;

    /** 关系标签。 */
    private String relationLabel;

    /** 绘制顺序，值越小越先绘制。 */
    private Integer sortOrder;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getSourceId() { return sourceId; }

    public void setSourceId(String sourceId) { this.sourceId = sourceId; }

    public String getTargetId() { return targetId; }

    public void setTargetId(String targetId) { this.targetId = targetId; }

    public String getRelationLabel() { return relationLabel; }

    public void setRelationLabel(String relationLabel) { this.relationLabel = relationLabel; }

    public Integer getSortOrder() { return sortOrder; }

    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
}
