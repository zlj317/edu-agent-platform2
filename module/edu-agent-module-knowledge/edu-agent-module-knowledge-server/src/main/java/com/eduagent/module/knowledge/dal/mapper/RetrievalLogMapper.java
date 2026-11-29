package com.eduagent.module.knowledge.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eduagent.module.knowledge.dal.dataobject.RetrievalLogDO;

/**
 * 检索日志 Mapper：提供 retrieval_log 表的基础 CRUD，命中率统计通过条件计数完成。
 */
public interface RetrievalLogMapper extends BaseMapper<RetrievalLogDO> {
}
