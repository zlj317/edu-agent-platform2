package com.eduagent.module.agent.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.module.agent.controller.admin.vo.ApiKeyCreateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ApiKeyRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelRespVO;
import com.eduagent.module.agent.controller.admin.vo.ModelUpdateReqVO;
import com.eduagent.module.agent.controller.admin.vo.ProviderRespVO;
import com.eduagent.module.agent.controller.admin.vo.RoutingRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigRespVO;
import com.eduagent.module.agent.controller.admin.vo.SystemConfigUpdateReqVO;
import com.eduagent.module.agent.service.SystemSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统设置接口：模型与供应商、模型路由、配置中心与开放密钥。
 *
 * <p>接口前缀 {@code /api/v1/system}，与旧实现 URL 保持一致；
 * Controller 只调用 Service，不直接访问 Mapper。</p>
 */
@RestController
@RequestMapping("/api/v1/system")
public class SystemSettingsController {

    /** 系统设置服务。 */
    private final SystemSettingsService systemSettingsService;

    /**
     * 构造函数，注入系统设置服务。
     *
     * @param systemSettingsService 系统设置服务
     */
    public SystemSettingsController(SystemSettingsService systemSettingsService) {
        this.systemSettingsService = systemSettingsService;
    }

    /**
     * 查询模型列表。
     *
     * @return 模型列表
     */
    @GetMapping("/models")
    public ApiResult<List<ModelRespVO>> models() {
        return ApiResult.ok(systemSettingsService.listModels());
    }

    /**
     * 更新模型权重 / 启用状态并真实落库。
     *
     * @param id  模型 ID
     * @param req 请求体，可含 weight、enabled
     * @return 更新后的模型
     */
    @PutMapping("/models/{id}")
    public ApiResult<ModelRespVO> updateModel(@PathVariable String id, @RequestBody ModelUpdateReqVO req) {
        return ApiResult.ok(systemSettingsService.updateModel(id, req));
    }

    /**
     * 查询模型供应商列表。
     *
     * @return 供应商列表
     */
    @GetMapping("/providers")
    public ApiResult<List<ProviderRespVO>> providers() {
        return ApiResult.ok(systemSettingsService.listProviders());
    }

    /**
     * 查询模型路由表（由 platform_model 实时计算，按权重降序）。
     *
     * @return 路由列表
     */
    @GetMapping("/routing")
    public ApiResult<List<RoutingRespVO>> routing() {
        return ApiResult.ok(systemSettingsService.listRouting());
    }

    /**
     * 查询系统配置项列表。
     *
     * @return 配置项列表
     */
    @GetMapping("/configs")
    public ApiResult<List<SystemConfigRespVO>> configs() {
        return ApiResult.ok(systemSettingsService.listConfigs());
    }

    /**
     * 按配置键更新配置值并刷新更新时间。
     *
     * @param key 配置键
     * @param req 请求体，含 value
     * @return 更新后的配置项
     */
    @PutMapping("/configs/{key}")
    public ApiResult<SystemConfigRespVO> updateConfig(@PathVariable String key,
                                                      @RequestBody SystemConfigUpdateReqVO req) {
        return ApiResult.ok(systemSettingsService.updateConfig(key, req));
    }

    /**
     * 查询开放 API Key 列表。
     *
     * @return 密钥列表
     */
    @GetMapping("/apikeys")
    public ApiResult<List<ApiKeyRespVO>> apiKeys() {
        return ApiResult.ok(systemSettingsService.listApiKeys());
    }

    /**
     * 创建开放 API Key（生成 sk- 前缀并落库）。
     *
     * @param req 请求体，含 name、scopes
     * @return 新建的密钥
     */
    @PostMapping("/apikeys")
    public ApiResult<ApiKeyRespVO> createApiKey(@RequestBody ApiKeyCreateReqVO req) {
        return ApiResult.ok(systemSettingsService.createApiKey(req));
    }
}
