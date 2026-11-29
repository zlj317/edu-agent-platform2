package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.prompt.PromptService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Prompt 中心接口分组：Prompt 列表、选项、详情、版本保存、灰度发布、回滚与版本对比。
 *
 * <p>接口前缀：{@code /api/v1/prompts}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；写操作（保存版本、发布、回滚）记录租户与操作人用于审计。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，data 为 Prompt 或版本相关信息。</p>
 */
@RestController
@RequestMapping("/api/v1/prompts")
public class PromptController {

    /** Prompt 服务，负责模板、版本与灰度发布逻辑。 */
    private final PromptService promptService;

    /**
     * 构造函数，注入 Prompt 服务。
     *
     * @param promptService Prompt 服务
     */
    public PromptController(PromptService promptService) {
        this.promptService = promptService;
    }

    /**
     * 查询 Prompt 列表。
     *
     * @return Prompt 列表
     */
    @GetMapping
    public ApiResult<List<Map<String, Object>>> list() {
        return ApiResult.ok(promptService.list());
    }

    /**
     * 查询 Prompt 下拉选项（用于其他表单选择）。
     *
     * @return 精简选项列表
     */
    @GetMapping("/options")
    public ApiResult<List<Map<String, Object>>> options() {
        return ApiResult.ok(promptService.options());
    }

    /**
     * 查询单个 Prompt 详情（含版本信息）。
     *
     * @param id Prompt ID
     * @return Prompt 详情
     */
    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResult.ok(promptService.detail(id));
    }

    /**
     * 保存新版本（草稿）。
     *
     * @param id   Prompt ID
     * @param body 请求体，读取 content（内容，默认 null）与 note（变更说明，默认“控制台保存草稿”）
     * @return 新版本信息
     */
    @PostMapping("/{id}/versions")
    public ApiResult<Map<String, Object>> saveVersion(@PathVariable String id,
                                                      @RequestBody Map<String, Object> body) {
        // 保存草稿需记录租户与操作人，便于版本溯源
        Session session = RequestSupport.session();
        return ApiResult.ok(promptService.saveVersion(id, RequestSupport.str(body, "content", null),
                RequestSupport.str(body, "note", "控制台保存草稿"), session.userName(),
                session.tenantId(), session.userName()));
    }

    /**
     * 发布指定版本，支持灰度比例配置。
     *
     * @param id   Prompt ID
     * @param body 请求体，读取 version（版本号）、grayPercent（灰度百分比，默认 100）、
     *             target（分流策略，默认“按租户 + 用户哈希分流”）
     * @return 发布结果
     */
    @PostMapping("/{id}/publish")
    public ApiResult<Map<String, Object>> publish(@PathVariable String id,
                                                  @RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(promptService.publish(id, RequestSupport.str(body, "version", ""),
                // grayPercent 表示灰度流量百分比（0-100），默认 100 即全量
                RequestSupport.intVal(body, "grayPercent", 100),
                RequestSupport.str(body, "target", "按租户 + 用户哈希分流"),
                session.tenantId(), session.userName()));
    }

    /**
     * 回滚到指定历史版本。
     *
     * @param id   Prompt ID
     * @param body 请求体，读取 version（目标版本号）
     * @return 回滚结果
     */
    @PostMapping("/{id}/rollback")
    public ApiResult<Map<String, Object>> rollback(@PathVariable String id,
                                                   @RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(promptService.rollback(id, RequestSupport.str(body, "version", ""),
                session.tenantId(), session.userName()));
    }

    /**
     * 对比两个版本的内容差异。
     *
     * @param id   Prompt ID
     * @param from 起始版本号
     * @param to   目标版本号
     * @return 差异结果
     */
    @GetMapping("/{id}/diff")
    public ApiResult<Map<String, Object>> diff(@PathVariable String id,
                                               @RequestParam String from,
                                               @RequestParam String to) {
        // 只读操作，直接按版本号计算 diff
        return ApiResult.ok(promptService.diff(id, from, to));
    }
}
