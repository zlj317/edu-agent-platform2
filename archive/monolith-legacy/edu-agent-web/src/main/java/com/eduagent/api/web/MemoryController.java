package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.memory.MemoryService;
import com.eduagent.spi.model.MemoryItem;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static com.eduagent.common.Maps.of;

/**
 * 记忆中心接口分组：记忆条目查询、写入、删除、冲突查看与冲突处理。
 *
 * <p>接口前缀：{@code /api/v1/memory}。</p>
 * <p>鉴权要求：需登录（Bearer Token），数据按会话租户隔离；未显式指定 userId 时默认查询当前用户。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，列表接口同时返回统计与记忆写入策略。</p>
 */
@RestController
@RequestMapping("/api/v1/memory")
public class MemoryController {

    /** 记忆服务，负责三层记忆（长期/情景等）的读写与冲突处理。 */
    private final MemoryService memory;

    /**
     * 构造函数，注入记忆服务。
     *
     * @param memory 记忆服务
     */
    public MemoryController(MemoryService memory) {
        this.memory = memory;
    }

    /**
     * 查询记忆条目，可按用户与类型过滤，并附带统计与写入策略。
     *
     * @param userId 用户 ID（可选，缺省取当前登录用户）
     * @param type   记忆类型（可选，如“长期记忆”“情景记忆”）
     * @return items 列表、总数、各类型数量、冲突数以及 writePolicy 策略配置
     */
    @GetMapping
    public ApiResult<Map<String, Object>> list(@RequestParam(required = false) String userId,
                                               @RequestParam(required = false) String type) {
        Session session = RequestSupport.session();
        // 未指定用户时默认查询当前登录用户，避免越权查看他人记忆
        String uid = userId == null || userId.isBlank() ? session.userId() : userId;
        // 先按用户取全部记忆，再按类型做内存过滤
        List<MemoryItem> items = memory.list(session.tenantId(), uid).stream()
                .filter(m -> type == null || type.isBlank() || type.equals(m.type()))
                .toList();
        // 冲突数按租户维度统计
        long conflicts = memory.conflicts(session.tenantId()).size();
        // 分别统计长期记忆与情景记忆数量
        long longTerm = items.stream().filter(m -> "长期记忆".equals(m.type())).count();
        long episode = items.stream().filter(m -> "情景记忆".equals(m.type())).count();
        // writePolicy 为记忆写入策略：置信度阈值 0.6、去重相似度 0.92、TTL 180 天、开启冲突队列
        return ApiResult.ok(of("items", items, "total", items.size(), "longTerm", longTerm,
                "episode", episode, "conflicts", conflicts,
                "writePolicy", of("confidenceThreshold", 0.6, "dedupeSimilarity", 0.92,
                        "ttlDays", 180, "conflictQueue", true)));
    }

    /**
     * 新增一条记忆。
     *
     * @param body 请求体，读取 userId（默认当前用户）、type（默认“长期记忆”）、key、content，
     *             以及 confidence（置信度，默认 0.8）
     * @return 新增的记忆条目
     */
    @PostMapping
    public ApiResult<MemoryItem> add(@RequestBody Map<String, Object> body) {
        Session session = RequestSupport.session();
        // 默认归属当前用户，允许显式指定
        String userId = RequestSupport.str(body, "userId", session.userId());
        return ApiResult.ok(memory.add(session.tenantId(), userId,
                RequestSupport.str(body, "type", "长期记忆"),
                RequestSupport.str(body, "key", "自定义记忆"),
                RequestSupport.str(body, "content", ""),
                // 置信度按 double 解析，缺省为 0.8
                Double.parseDouble(String.valueOf(body.getOrDefault("confidence", 0.8)))));
    }

    /**
     * 删除指定记忆条目。
     *
     * @param id 记忆条目 ID
     * @return 空成功响应
     */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable String id) {
        memory.delete(id);
        return ApiResult.ok();
    }

    /**
     * 查询当前租户下的记忆冲突列表。
     *
     * @return 冲突记忆列表
     */
    @GetMapping("/conflicts")
    public ApiResult<List<MemoryItem>> conflicts() {
        Session session = RequestSupport.session();
        return ApiResult.ok(memory.conflicts(session.tenantId()));
    }

    /**
     * 处理（裁决）指定记忆冲突。
     *
     * @param id   冲突条目 ID
     * @param body 请求体，读取 action（处理动作，默认 "keep" 保留）
     * @return 处理后的记忆条目
     */
    @PostMapping("/{id}/resolve")
    public ApiResult<MemoryItem> resolve(@PathVariable String id,
                                         @RequestBody Map<String, Object> body) {
        // action 表示裁决方式，缺省保留原记忆
        return ApiResult.ok(memory.resolve(id, RequestSupport.str(body, "action", "keep")));
    }
}
