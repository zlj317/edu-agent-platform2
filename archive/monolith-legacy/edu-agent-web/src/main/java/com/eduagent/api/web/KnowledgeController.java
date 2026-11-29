package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.rag.KnowledgeService;
import jakarta.servlet.http.HttpServletRequest;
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

/**
 * 知识库（RAG）接口分组：知识库列表、文档管理、检索、预览与重建索引。
 *
 * <p>接口前缀：{@code /api/v1/knowledge}。</p>
 * <p>鉴权要求：需登录（Bearer Token）；检索与写操作以会话中的租户隔离数据，
 * 并记录操作人与客户端 IP 用于审计。</p>
 * <p>返回结构约定：{@code ApiResult<T>}，data 为知识库/文档集合或检索结果。</p>
 */
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

    /** 知识库服务，负责文档入库、检索与预览。 */
    private final KnowledgeService knowledge;

    /**
     * 构造函数，注入知识库服务。
     *
     * @param knowledge 知识库服务
     */
    public KnowledgeController(KnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    /**
     * 查询知识库列表。
     *
     * @return 知识库列表
     */
    @GetMapping("/bases")
    public ApiResult<List<Map<String, Object>>> bases() {
        return ApiResult.ok(knowledge.bases());
    }

    /**
     * 查询文档列表，可按知识库与关键词过滤。
     *
     * @param kbId    知识库 ID（可选）
     * @param keyword 关键词（可选）
     * @return 文档列表
     */
    @GetMapping("/documents")
    public ApiResult<List<Map<String, Object>>> documents(@RequestParam(required = false) String kbId,
                                                          @RequestParam(required = false) String keyword) {
        return ApiResult.ok(knowledge.documents(kbId, keyword));
    }

    /**
     * 查询单个文档详情。
     *
     * @param id 文档 ID
     * @return 文档详情
     */
    @GetMapping("/documents/{id}")
    public ApiResult<Map<String, Object>> document(@PathVariable String id) {
        return ApiResult.ok(knowledge.document(id));
    }

    /**
     * 查询文档下拉选项（用于其他表单选择）。
     *
     * @return 精简文档选项列表
     */
    @GetMapping("/doc-options")
    public ApiResult<List<Map<String, Object>>> docOptions() {
        return ApiResult.ok(knowledge.docOptions());
    }

    /**
     * 上传（登记）文档：解析内容并触发向量化入库。
     *
     * @param body    请求体，读取 kbId（默认 KB-01）、name（默认“未命名文档”）、type（默认 PDF）、content
     * @param request 原始请求，用于获取客户端 IP
     * @return 上传后的文档信息
     */
    @PostMapping("/documents")
    public ApiResult<Map<String, Object>> upload(@RequestBody Map<String, Object> body,
                                                 HttpServletRequest request) {
        // 入库需绑定租户与操作人，便于权限隔离与审计
        Session session = RequestSupport.session();
        return ApiResult.ok(knowledge.upload(RequestSupport.str(body, "kbId", "KB-01"),
                RequestSupport.str(body, "name", "未命名文档"),
                RequestSupport.str(body, "type", "PDF"),
                RequestSupport.str(body, "content", null),
                session.userName(), session.tenantId(), session.userName(), request.getRemoteAddr()));
    }

    /**
     * 重建文档索引（重新分块与向量化）。
     *
     * @param id 文档 ID
     * @return 重建结果
     */
    @PostMapping("/documents/{id}/reindex")
    public ApiResult<Map<String, Object>> reindex(@PathVariable String id) {
        Session session = RequestSupport.session();
        return ApiResult.ok(knowledge.reindex(id, session.tenantId(), session.userName()));
    }

    /**
     * 删除文档。
     *
     * @param id 文档 ID
     * @return 空成功响应
     */
    @DeleteMapping("/documents/{id}")
    public ApiResult<Void> delete(@PathVariable String id) {
        // 删除需带租户与操作人，服务层据此校验权限并写审计
        Session session = RequestSupport.session();
        knowledge.deleteDoc(id, session.tenantId(), session.userName());
        return ApiResult.ok();
    }

    /**
     * 知识检索：支持混合检索与重排。
     *
     * @param q       查询语句
     * @param kbId    限定知识库 ID（可选）
     * @param topK    返回条数，默认 5
     * @param hybrid  是否启用混合检索（关键词 + 向量），默认 true
     * @param rerank  是否启用重排，默认 true
     * @param request 原始请求，用于获取客户端 IP
     * @return 检索结果
     */
    @GetMapping("/search")
    public ApiResult<Map<String, Object>> search(@RequestParam String q,
                                                 @RequestParam(required = false) String kbId,
                                                 @RequestParam(defaultValue = "5") int topK,
                                                 @RequestParam(defaultValue = "true") boolean hybrid,
                                                 @RequestParam(defaultValue = "true") boolean rerank,
                                                 HttpServletRequest request) {
        Session session = RequestSupport.session();
        // 未指定知识库时传空列表，表示在租户全部知识库范围内检索
        List<String> kbIds = kbId == null || kbId.isBlank() ? List.of() : List.of(kbId);
        return ApiResult.ok(knowledge.search(session.tenantId(), q, kbIds, topK, hybrid, rerank,
                session.userName(), request.getRemoteAddr()));
    }

    /**
     * 预览文档内容（含分块结果）。
     *
     * @param docId 文档 ID
     * @return 预览内容
     */
    @GetMapping("/preview/{docId}")
    public ApiResult<Map<String, Object>> preview(@PathVariable String docId) {
        return ApiResult.ok(knowledge.preview(docId));
    }
}
