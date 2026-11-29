package com.eduagent.module.teaching.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 知识点数据对象，对应表 {@code teaching_knowledge_point}。
 *
 * <p>同一张表同时承载两类视图：学情知识图谱节点（graphEnabled = 1，携带布局坐标）
 * 与热力图 / 组卷知识点（heatEnabled = 1，按 heatOrder 排序）。</p>
 */
@TableName("teaching_knowledge_point")
public class TeachingKnowledgePointDO extends BaseDO {

    /** 知识点 ID，主键（如 n1、kp-1）。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 知识点名称。 */
    private String name;

    /** 节点类型：course / unit / skill。 */
    private String nodeType;

    /** 图谱横向坐标（0~100）。 */
    private Double posX;

    /** 图谱纵向坐标（0~100）。 */
    private Double posY;

    /** 是否参与热力图统计：0 否、1 是。 */
    private Integer heatEnabled;

    /** 热力图列顺序。 */
    private Integer heatOrder;

    /** 是否参与知识图谱：0 否、1 是。 */
    private Integer graphEnabled;

    /** 图谱节点顺序。 */
    private Integer nodeOrder;

    public String getId() { return id; }

    public void setId(String id) { this.id = id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public String getNodeType() { return nodeType; }

    public void setNodeType(String nodeType) { this.nodeType = nodeType; }

    public Double getPosX() { return posX; }

    public void setPosX(Double posX) { this.posX = posX; }

    public Double getPosY() { return posY; }

    public void setPosY(Double posY) { this.posY = posY; }

    public Integer getHeatEnabled() { return heatEnabled; }

    public void setHeatEnabled(Integer heatEnabled) { this.heatEnabled = heatEnabled; }

    public Integer getHeatOrder() { return heatOrder; }

    public void setHeatOrder(Integer heatOrder) { this.heatOrder = heatOrder; }

    public Integer getGraphEnabled() { return graphEnabled; }

    public void setGraphEnabled(Integer graphEnabled) { this.graphEnabled = graphEnabled; }

    public Integer getNodeOrder() { return nodeOrder; }

    public void setNodeOrder(Integer nodeOrder) { this.nodeOrder = nodeOrder; }
}
