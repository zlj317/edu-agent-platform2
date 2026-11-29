package com.eduagent.module.knowledge.dal.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eduagent.framework.mybatis.BaseDO;

/**
 * 检索日志数据对象，对应表 {@code retrieval_log}。
 *
 * <p>每次检索（含缓存命中）都会落一条日志，知识库 30 天命中率即由本表实时聚合：
 * 分母为检索范围包含该知识库的次数，分子为命中结果包含该知识库的次数。</p>
 */
@TableName("retrieval_log")
public class RetrievalLogDO extends BaseDO {

    /** 日志 ID，主键。 */
    @TableId(type = IdType.INPUT)
    private String id;

    /** 租户 ID。 */
    private String tenantId;

    /** 操作人。 */
    private String actor;

    /** 来源 IP。 */
    private String ip;

    /** 原始查询语句。 */
    @TableField("query_text")
    private String queryText;

    /** 改写后的查询语句。 */
    private String rewritten;

    /** 本次检索覆盖的知识库 ID，英文逗号分隔。 */
    private String kbIds;

    /** 本次命中结果涉及的知识库 ID，英文逗号分隔。 */
    private String hitKbIds;

    /** 返回条数上限。 */
    private Integer topK;

    /** 是否启用混合召回：0 否、1 是。 */
    private Integer hybrid;

    /** 是否启用重排：0 否、1 是。 */
    private Integer rerank;

    /** 检索策略说明。 */
    private String strategy;

    /** 向量召回的候选数量。 */
    private Integer vectorCandidates;

    /** BM25 召回的候选数量。 */
    private Integer bm25Candidates;

    /** 实际命中条数。 */
    private Integer hitCount;

    /** 检索耗时（毫秒）。 */
    private Long latencyMs;

    /** 执行结果：成功 / 失败。 */
    private String status;

    /** 是否命中 Redis 缓存：0 否、1 是。 */
    private Integer cacheHit;

    /** 检索时间（展示用字符串）。 */
    private String createdAt;

    /** 获取日志 ID。 @return 日志 ID */
    public String getId() { return id; }

    /** 设置日志 ID。 @param id 日志 ID */
    public void setId(String id) { this.id = id; }

    /** 获取租户 ID。 @return 租户 ID */
    public String getTenantId() { return tenantId; }

    /** 设置租户 ID。 @param tenantId 租户 ID */
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /** 获取操作人。 @return 操作人 */
    public String getActor() { return actor; }

    /** 设置操作人。 @param actor 操作人 */
    public void setActor(String actor) { this.actor = actor; }

    /** 获取来源 IP。 @return 来源 IP */
    public String getIp() { return ip; }

    /** 设置来源 IP。 @param ip 来源 IP */
    public void setIp(String ip) { this.ip = ip; }

    /** 获取原始查询。 @return 原始查询 */
    public String getQueryText() { return queryText; }

    /** 设置原始查询。 @param queryText 原始查询 */
    public void setQueryText(String queryText) { this.queryText = queryText; }

    /** 获取改写后查询。 @return 改写后查询 */
    public String getRewritten() { return rewritten; }

    /** 设置改写后查询。 @param rewritten 改写后查询 */
    public void setRewritten(String rewritten) { this.rewritten = rewritten; }

    /** 获取覆盖的知识库 ID 串。 @return 知识库 ID 串 */
    public String getKbIds() { return kbIds; }

    /** 设置覆盖的知识库 ID 串。 @param kbIds 知识库 ID 串 */
    public void setKbIds(String kbIds) { this.kbIds = kbIds; }

    /** 获取命中的知识库 ID 串。 @return 命中的知识库 ID 串 */
    public String getHitKbIds() { return hitKbIds; }

    /** 设置命中的知识库 ID 串。 @param hitKbIds 命中的知识库 ID 串 */
    public void setHitKbIds(String hitKbIds) { this.hitKbIds = hitKbIds; }

    /** 获取返回条数上限。 @return topK */
    public Integer getTopK() { return topK; }

    /** 设置返回条数上限。 @param topK topK */
    public void setTopK(Integer topK) { this.topK = topK; }

    /** 获取是否混合召回。 @return 0 否、1 是 */
    public Integer getHybrid() { return hybrid; }

    /** 设置是否混合召回。 @param hybrid 0 否、1 是 */
    public void setHybrid(Integer hybrid) { this.hybrid = hybrid; }

    /** 获取是否重排。 @return 0 否、1 是 */
    public Integer getRerank() { return rerank; }

    /** 设置是否重排。 @param rerank 0 否、1 是 */
    public void setRerank(Integer rerank) { this.rerank = rerank; }

    /** 获取检索策略说明。 @return 策略说明 */
    public String getStrategy() { return strategy; }

    /** 设置检索策略说明。 @param strategy 策略说明 */
    public void setStrategy(String strategy) { this.strategy = strategy; }

    /** 获取向量候选数。 @return 向量候选数 */
    public Integer getVectorCandidates() { return vectorCandidates; }

    /** 设置向量候选数。 @param vectorCandidates 向量候选数 */
    public void setVectorCandidates(Integer vectorCandidates) { this.vectorCandidates = vectorCandidates; }

    /** 获取 BM25 候选数。 @return BM25 候选数 */
    public Integer getBm25Candidates() { return bm25Candidates; }

    /** 设置 BM25 候选数。 @param bm25Candidates BM25 候选数 */
    public void setBm25Candidates(Integer bm25Candidates) { this.bm25Candidates = bm25Candidates; }

    /** 获取命中条数。 @return 命中条数 */
    public Integer getHitCount() { return hitCount; }

    /** 设置命中条数。 @param hitCount 命中条数 */
    public void setHitCount(Integer hitCount) { this.hitCount = hitCount; }

    /** 获取检索耗时。 @return 耗时（毫秒） */
    public Long getLatencyMs() { return latencyMs; }

    /** 设置检索耗时。 @param latencyMs 耗时（毫秒） */
    public void setLatencyMs(Long latencyMs) { this.latencyMs = latencyMs; }

    /** 获取执行结果。 @return 执行结果 */
    public String getStatus() { return status; }

    /** 设置执行结果。 @param status 执行结果 */
    public void setStatus(String status) { this.status = status; }

    /** 获取是否命中缓存。 @return 0 否、1 是 */
    public Integer getCacheHit() { return cacheHit; }

    /** 设置是否命中缓存。 @param cacheHit 0 否、1 是 */
    public void setCacheHit(Integer cacheHit) { this.cacheHit = cacheHit; }

    /** 获取检索时间展示串。 @return 时间展示串 */
    public String getCreatedAt() { return createdAt; }

    /** 设置检索时间展示串。 @param createdAt 时间展示串 */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
