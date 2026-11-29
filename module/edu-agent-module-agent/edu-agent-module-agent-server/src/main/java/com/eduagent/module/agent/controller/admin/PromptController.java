package com.eduagent.module.agent.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.agent.controller.admin.vo.PromptDiffRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptOptionRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptPublishReqVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRespVO;
import com.eduagent.module.agent.controller.admin.vo.PromptRollbackReqVO;
import com.eduagent.module.agent.controller.admin.vo.PromptSaveVersionReqVO;
import com.eduagent.module.agent.controller.admin.vo.PromptVersionRespVO;
import com.eduagent.module.agent.service.PromptService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Prompt 中心接口：列表、选项、详情、版本保存、灰度发布、回滚与版本对比。
 *
 * <p>接口前缀 {@code /api/v1/prompts}，URL 与返回字段与旧实现保持一致；Controller 只调用 Service。</p>
 */
@RestController
@RequestMapping("/api/v1/prompts")
public class PromptController {

    /** Prompt 服务。 */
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
    public ApiResult<List<PromptRespVO>> list() {
        return ApiResult.ok(promptService.list());
    }

    /**
     * 查询 Prompt 下拉选项。
     *
     * @return 精简选项列表
     */
    @GetMapping("/options")
    public ApiResult<List<PromptOptionRespVO>> options() {
        return ApiResult.ok(promptService.options());
    }

    /**
     * 查询 Prompt 详情。
     *
     * @param id Prompt ID
     * @return Prompt 详情
     */
    @GetMapping("/{id}")
    public ApiResult<PromptRespVO> detail(@PathVariable String id) {
        return ApiResult.ok(promptService.detail(id));
    }

    /**
     * 保存新版本（草稿）。
     *
     * @param id  Prompt ID
     * @param req 请求体，content 可空，note 缺省为“控制台保存草稿”
     * @return 新版本信息
     */
    @PostMapping("/{id}/versions")
    public ApiResult<PromptVersionRespVO> saveVersion(@PathVariable String id,
                                                      @RequestBody PromptSaveVersionReqVO req) {
        Session session = RequestSupport.session();
        PromptSaveVersionReqVO normalized = new PromptSaveVersionReqVO(
                req == null ? null : req.content(),
                req == null || req.note() == null ? "控制台保存草稿" : req.note());
        return ApiResult.ok(promptService.saveVersion(id, normalized, session.userName(),
                session.tenantId(), session.userName()));
    }

    /**
     * 发布指定版本（支持灰度比例）。
     *
     * @param id  Prompt ID
     * @param req 请求体，version 缺省为空串，grayPercent 缺省 100，target 缺省按哈希分流
     * @return 发布后的 Prompt
     */
    @PostMapping("/{id}/publish")
    public ApiResult<PromptRespVO> publish(@PathVariable String id,
                                           @RequestBody PromptPublishReqVO req) {
        Session session = RequestSupport.session();
        String version = req == null || req.version() == null ? "" : req.version();
        int grayPercent = req == null || req.grayPercent() == null ? 100 : req.grayPercent();
        String target = req == null || req.target() == null ? "按租户 + 用户哈希分流" : req.target();
        return ApiResult.ok(promptService.publish(id, version, grayPercent, target,
                session.tenantId(), session.userName()));
    }

    /**
     * 回滚到指定历史版本。
     *
     * @param id  Prompt ID
     * @param req 请求体，version 缺省为空串
     * @return 回滚后的 Prompt
     */
    @PostMapping("/{id}/rollback")
    public ApiResult<PromptRespVO> rollback(@PathVariable String id,
                                            @RequestBody PromptRollbackReqVO req) {
        Session session = RequestSupport.session();
        String version = req == null || req.version() == null ? "" : req.version();
        return ApiResult.ok(promptService.rollback(id, version, session.tenantId(), session.userName()));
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
    public ApiResult<PromptDiffRespVO> diff(@PathVariable String id,
                                            @RequestParam String from,
                                            @RequestParam String to) {
        return ApiResult.ok(promptService.diff(id, from, to));
    }
}
