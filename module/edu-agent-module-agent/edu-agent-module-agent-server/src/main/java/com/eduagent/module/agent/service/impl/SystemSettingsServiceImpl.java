package com.eduagent.module.agent.service.impl;

import com.eduagent.module.agent.controller.admin.vo.ApiKeyCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ApiKeyRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ProviderRespVO;
import com.eduagent.module.agent.controller.admin.vo.RoutingRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigUpdateReqVO;
import com.eduagent.module.agent.manager.CatalogManager;
import com.eduagent.module.agent.manager.SystemSettingsManager;
import com.eduagent.module.agent.service.SystemSettingsService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 系统设置服务实现：模型 / 供应商复用平台目录，配置、路由与密钥走系统设置管理器。
 */
@Service
public class SystemSettingsServiceImpl implements SystemSettingsService {

    /** 平台目录管理器：模型与供应商查询。 */
    private final CatalogManager catalogManager;

    /** 系统设置管理器：配置、路由与密钥读写。 */
    private final SystemSettingsManager systemSettingsManager;

    /**
     * 构造函数，注入目录与设置管理器。
     *
     * @param catalogManager        平台目录管理器
     * @param systemSettingsManager 系统设置管理器
     */
    public SystemSettingsServiceImpl(CatalogManager catalogManager,
                                     SystemSettingsManager systemSettingsManager) {
        this.catalogManager = catalogManager;
        this.systemSettingsManager = systemSettingsManager;
    }

    /**
     * 查询模型列表。
     *
     * @return 模型视图列表
     */
    @Override
    public List<ModelRespVO> listModels() {
        return catalogManager.listModels();
    }

    /**
     * 更新模型权重 / 启用状态并落库。
     *
     * @param id  模型 ID
     * @param req 请求参数
     * @return 更新后的模型视图
     */
    @Override
    public ModelRespVO updateModel(String id, ModelUpdateReqVO req) {
        return catalogManager.updateModelSettings(id, req.weight(), req.enabled());
    }

    /**
     * 查询供应商列表。
     *
     * @return 供应商视图列表
     */
    @Override
    public List<ProviderRespVO> listProviders() {
        return catalogManager.listProviders();
    }

    /**
     * 查询模型路由表。
     *
     * @return 路由视图列表
     */
    @Override
    public List<RoutingRespVO> listRouting() {
        return systemSettingsManager.listRouting();
    }

    /**
     * 查询系统配置项列表。
     *
     * @return 配置视图列表
     */
    @Override
    public List<SystemConfigRespVO> listConfigs() {
        return systemSettingsManager.listConfigs();
    }

    /**
     * 按配置键更新配置值。
     *
     * @param key 配置键
     * @param req 请求参数
     * @return 更新后的配置视图
     */
    @Override
    public SystemConfigRespVO updateConfig(String key, SystemConfigUpdateReqVO req) {
        return systemSettingsManager.updateConfig(key, req.value());
    }

    /**
     * 查询开放 API Key 列表。
     *
     * @return 密钥视图列表
     */
    @Override
    public List<ApiKeyRespVO> listApiKeys() {
        return systemSettingsManager.listApiKeys();
    }

    /**
     * 创建开放 API Key。
     *
     * @param req 请求参数
     * @return 新建的密钥视图
     */
    @Override
    public ApiKeyRespVO createApiKey(ApiKeyCreateReqVO req) {
        return systemSettingsManager.createApiKey(req.name(), req.scopes());
    }
}
