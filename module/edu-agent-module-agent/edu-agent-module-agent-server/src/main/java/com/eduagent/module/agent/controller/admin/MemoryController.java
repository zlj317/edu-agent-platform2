package com.eduagent.module.agent.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.agent.controller.admin.vo.MemoryAddReqVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryItemRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryListRespVO;
import com.eduagent.module.agent.controller.admin.vo.MemoryResolveReqVO;
import com.eduagent.module.agent.service.MemoryService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 记忆中心接口：记忆查询、写入、删除、冲突查看与冲突处理。
 *
 * <p>接口前缀 {@code /api/v1/memory}，URL 与返回字段与旧实现保持一致；Controller 只调用 Service。</p>
 */
@RestController
@RequestMapping("/api/v1/memory")
public class MemoryController {

    /** 记忆服务。 */
    private final MemoryService memoryService;

    /**
     * 构造函数，注入记忆服务。
     *
     * @param memoryService 记忆服务
     */
    public MemoryController(MemoryService memoryService) {
        this.memoryService = memoryService;
    }

    /**
     * 查询记忆条目。
     *
     * @param userId 用户 ID（可选，缺省取当前登录用户）
     * @param type   记忆类型（可选）
     * @return 记忆列表视图
     */
    @GetMapping
    public ApiResult<MemoryListRespVO> list(@RequestParam(required = false) String userId,
                                            @RequestParam(required = false) String type) {
        Session session = RequestSupport.session();
        // 未指定用户时默认查询当前登录用户，避免越权查看他人记忆
        String uid = userId == null || userId.isBlank() ? session.userId() : userId;
        return ApiResult.ok(memoryService.list(session.tenantId(), uid, type));
    }

    /**
     * 新增一条记忆。
     *
     * @param body 请求体，userId 缺省当前用户、type 缺省长期记忆、confidence 缺省 0.8
     * @return 新增的记忆条目
     */
    @PostMapping
    public ApiResult<MemoryItemRespVO> add(@RequestBody MemoryAddReqVO body) {
        Session session = RequestSupport.session();
        String userId = body == null || body.userId() == null ? session.userId() : body.userId();
        String type = body == null || body.type() == null ? "长期记忆" : body.type();
        String key = body == null || body.key() == null ? "自定义记忆" : body.key();
        String content = body == null || body.content() == null ? "" : body.content();
        double confidence = body == null || body.confidence() == null ? 0.8 : body.confidence();
        return ApiResult.ok(memoryService.add(session.tenantId(), userId, type, key, content, confidence));
    }

    /**
     * 删除指定记忆条目。
     *
     * @param id 记忆条目 ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable String id) {
        memoryService.delete(id);
        return ApiResult.ok();
    }

    /**
     * 查询当前租户下的记忆冲突列表。
     *
     * @return 冲突记忆列表
     */
    @GetMapping("/conflicts")
    public ApiResult<List<MemoryItemRespVO>> conflicts() {
        Session session = RequestSupport.session();
        return ApiResult.ok(memoryService.conflicts(session.tenantId()));
    }

    /**
     * 处理指定记忆冲突。
     *
     * @param id   冲突条目 ID
     * @param body 请求体，action 缺省 keep
     * @return 处理后的记忆条目
     */
    @PostMapping("/{id}/resolve")
    public ApiResult<MemoryItemRespVO> resolve(@PathVariable String id,
                                               @RequestBody MemoryResolveReqVO body) {
        String action = body == null || body.action() == null ? "keep" : body.action();
        return ApiResult.ok(memoryService.resolve(id, action));
    }
}
