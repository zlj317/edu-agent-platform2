package com.eduagent.module.govern.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.govern.dal.dataobject.EvalRunDO;
import com.eduagent.module.govern.dal.dataobject.EvalTaskDO;
import com.eduagent.module.govern.dal.mapper.EvalRunMapper;
import com.eduagent.module.govern.dal.mapper.EvalTaskMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 评测管理器：封装 eval_task / eval_run 的读取与运行记录写入。
 */
@Component
public class EvalManager {

    /** 评测任务 Mapper。 */
    private final EvalTaskMapper evalTaskMapper;

    /** 评测运行 Mapper。 */
    private final EvalRunMapper evalRunMapper;

    /**
     * 构造函数。
     *
     * @param evalTaskMapper 评测任务 Mapper
     * @param evalRunMapper  评测运行 Mapper
     */
    public EvalManager(EvalTaskMapper evalTaskMapper, EvalRunMapper evalRunMapper) {
        this.evalTaskMapper = evalTaskMapper;
        this.evalRunMapper = evalRunMapper;
    }

    /**
     * 查询评测数据集（按 ID 升序）。
     *
     * @return 数据集列表
     */
    public List<EvalTaskDO> listDatasets() {
        return evalTaskMapper.selectList(new LambdaQueryWrapper<EvalTaskDO>()
                .orderByAsc(EvalTaskDO::getId));
    }

    /**
     * 查询评测数据集详情。
     *
     * @param id 数据集 ID
     * @return 数据集；不存在返回 null
     */
    public EvalTaskDO findDataset(String id) {
        return evalTaskMapper.selectById(id);
    }

    /**
     * 查询评测运行列表（按创建时间、ID 倒序）。
     *
     * @return 运行列表
     */
    public List<EvalRunDO> listRuns() {
        return evalRunMapper.selectList(new LambdaQueryWrapper<EvalRunDO>()
                .orderByDesc(EvalRunDO::getCreatedAt)
                .orderByDesc(EvalRunDO::getId));
    }

    /**
     * 查询评测运行详情。
     *
     * @param id 运行 ID
     * @return 运行记录；不存在返回 null
     */
    public EvalRunDO findRun(String id) {
        return evalRunMapper.selectById(id);
    }

    /**
     * 查询数据集最近一次运行。
     *
     * @param datasetId 数据集 ID
     * @return 最近运行；不存在返回 null
     */
    public EvalRunDO findLatestRun(String datasetId) {
        return evalRunMapper.selectOne(new LambdaQueryWrapper<EvalRunDO>()
                .eq(EvalRunDO::getDatasetId, datasetId)
                .orderByDesc(EvalRunDO::getCreatedAt)
                .last("LIMIT 1"));
    }

    /**
     * 写入评测运行。
     *
     * @param run 运行记录
     */
    public void createRun(EvalRunDO run) {
        evalRunMapper.insert(run);
    }

    /**
     * 查询发布门禁榜单使用的运行列表（按创建时间倒序）。
     *
     * @return 运行列表
     */
    public List<EvalRunDO> listRunsByCreatedAtDesc() {
        return evalRunMapper.selectList(new LambdaQueryWrapper<EvalRunDO>()
                .orderByDesc(EvalRunDO::getCreatedAt));
    }
}
