package com.eduagent.module.agent.service;

import com.eduagent.module.agent.controller.admin.vo.ApiKeyCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ApiKeyRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ProviderRespVO;
import com.eduagent.module.agent.controller.admin.vo.RoutingRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigUpdateReqVO;

import java.util.List;

/**
 * 系统设置服务接口：模型与供应商、模型路由、配置中心与开放密钥。
 */
public interface SystemSettingsService {

    /**
     * 查询模型列表。
     *
     * @return 模型视图列表
     */
    List<ModelRespVO> listModels();

    /**
     * 更新模型权重 / 启用状态并落库。
     *
     * @param id  模型 ID
     * @param req 请求参数
     * @return 更新后的模型视图
     */
    ModelRespVO updateModel(String id, ModelUpdateReqVO req);

    /**
     * 查询供应商列表。
     *
     * @return 供应商视图列表
     */
    List<ProviderRespVO> listProviders();

    /**
     * 查询模型路由表（按权重降序）。
     *
     * @return 路由视图列表
     */
    List<RoutingRespVO> listRouting();

    /**
     * 查询系统配置项列表。
     *
     * @return 配置视图列表
     */
    List<SystemConfigRespVO> listConfigs();

    /**
     * 按配置键更新配置值。
     *
     * @param key  配置键
     * @param req  请求参数
     * @return 更新后的配置视图
     */
    SystemConfigRespVO updateConfig(String key, SystemConfigUpdateReqVO req);

    /**
     * 查询开放 API Key 列表。
     *
     * @return 密钥视图列表
     */
    List<ApiKeyRespVO> listApiKeys();

    /**
     * 创建开放 API Key。
     *
     * @param req 请求参数
     * @return 新建的密钥视图
     */
    ApiKeyRespVO createApiKey(ApiKeyCreateReqVO req);
}
