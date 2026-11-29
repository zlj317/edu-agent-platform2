package com.eduagent.module.knowledge.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeBaseRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocDetailRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocOptionRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgePreviewRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeSearchRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeUploadReqVO;
import com.eduagent.module.knowledge.service.KnowledgeService;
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

/**
 * 知识库（RAG）接口：知识库列表、文档管理、检索、预览与重建索引。
 *
 * <p>接口前缀 {@code /api/v1/knowledge}，URL、请求参数与返回字段均与旧版实现保持一致；
 * Controller 只负责会话读取与参数转发，业务逻辑全部下沉到 Service / Manager。</p>
 */
@RestController
@RequestMapping("/api/v1/knowledge")
public class KnowledgeController {

    /** 知识库服务。 */
    private final KnowledgeService knowledgeService;

    /**
     * 构造函数，注入知识库服务。
     *
     * @param knowledgeService 知识库服务
     */
    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    /**
     * 查询知识库列表。
     *
     * @return 知识库列表
     */
    @GetMapping("/bases")
    public ApiResult<List<KnowledgeBaseRespVO>> bases() {
        return ApiResult.ok(knowledgeService.bases());
    }

    /**
     * 查询文档列表，可按知识库与关键词过滤。
     *
     * @param kbId    知识库 ID（可选）
     * @param keyword 关键词（可选）
     * @return 文档列表
     */
    @GetMapping("/documents")
    public ApiResult<List<KnowledgeDocRespVO>> documents(@RequestParam(required = false) String kbId,
                                                         @RequestParam(required = false) String keyword) {
        return ApiResult.ok(knowledgeService.documents(kbId, keyword));
    }

    /**
     * 查询单个文档详情。
     *
     * @param id 文档 ID
     * @return 文档详情
     */
    @GetMapping("/documents/{id}")
    public ApiResult<KnowledgeDocDetailRespVO> document(@PathVariable String id) {
        return ApiResult.ok(knowledgeService.document(id));
    }

    /**
     * 查询文档下拉选项。
     *
     * @return 文档选项列表
     */
    @GetMapping("/doc-options")
    public ApiResult<List<KnowledgeDocOptionRespVO>> docOptions() {
        return ApiResult.ok(knowledgeService.docOptions());
    }

    /**
     * 上传（登记）文档：解析内容并触发切片入库。
     *
     * @param body    请求体
     * @param request 原始请求，用于获取客户端 IP
     * @return 上传后的文档信息
     */
    @PostMapping("/documents")
    public ApiResult<KnowledgeDocRespVO> upload(@RequestBody KnowledgeUploadReqVO body,
                                                HttpServletRequest request) {
        // 入库需绑定租户与操作人，便于权限隔离与审计
        Session session = RequestSupport.session();
        return ApiResult.ok(knowledgeService.upload(body, session.tenantId(), session.userName(),
                session.userName(), request.getRemoteAddr()));
    }

    /**
     * 重建文档索引（重新分块与向量化）。
     *
     * @param id 文档 ID
     * @return 重建结果
     */
    @PostMapping("/documents/{id}/reindex")
    public ApiResult<KnowledgeDocRespVO> reindex(@PathVariable String id) {
        Session session = RequestSupport.session();
        return ApiResult.ok(knowledgeService.reindex(id, session.tenantId(), session.userName()));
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
        knowledgeService.deleteDoc(id, session.tenantId(), session.userName());
        return ApiResult.ok();
    }

    /**
     * 知识检索：支持混合检索与重排。
     *
     * @param q       查询语句
     * @param kbId    限定知识库 ID（可选）
     * @param topK    返回条数，默认 5
     * @param hybrid  是否启用混合检索，默认 true
     * @param rerank  是否启用重排，默认 true
     * @param request 原始请求，用于获取客户端 IP
     * @return 检索结果
     */
    @GetMapping("/search")
    public ApiResult<KnowledgeSearchRespVO> search(@RequestParam String q,
                                                   @RequestParam(required = false) String kbId,
                                                   @RequestParam(defaultValue = "5") int topK,
                                                   @RequestParam(defaultValue = "true") boolean hybrid,
                                                   @RequestParam(defaultValue = "true") boolean rerank,
                                                   HttpServletRequest request) {
        Session session = RequestSupport.session();
        // 未指定知识库时传空列表，表示在全部知识库范围内检索
        List<String> kbIds = kbId == null || kbId.isBlank() ? List.of() : List.of(kbId);
        return ApiResult.ok(knowledgeService.search(session.tenantId(), q, kbIds, topK, hybrid, rerank,
                session.userName(), request.getRemoteAddr()));
    }

    /**
     * 预览文档内容（含分块结果）。
     *
     * @param docId 文档 ID
     * @return 预览内容
     */
    @GetMapping("/preview/{docId}")
    public ApiResult<KnowledgePreviewRespVO> preview(@PathVariable String docId) {
        return ApiResult.ok(knowledgeService.preview(docId));
    }
}
