package com.eduagent.module.knowledge.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeBaseRespVO;
import com.eduagent.module.knowledge.controller.admin.vo.KnowledgeDocRespVO;
import com.eduagent.module.knowledge.service.KnowledgeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库 App 端接口：面向登录用户提供知识库与文档的只读浏览。
 */
@RestController
@RequestMapping("/api/v1/app/knowledge")
public class AppKnowledgeController {

    /** 知识库服务。 */
    private final KnowledgeService knowledgeService;

    /**
     * 构造函数。
     *
     * @param knowledgeService 知识库服务
     */
    public AppKnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    /**
     * 查询知识库列表。
     *
     * @return 知识库列表
     */
    @GetMapping("/bases")
    public ApiResult<List<KnowledgeBaseRespVO>> bases() {
        RequestSupport.session();
        return ApiResult.ok(knowledgeService.bases());
    }

    /**
     * 查询文档列表。
     *
     * @param kbId    知识库 ID
     * @param keyword 关键词
     * @return 文档列表
     */
    @GetMapping("/documents")
    public ApiResult<List<KnowledgeDocRespVO>> documents(@RequestParam(required = false) String kbId,
                                                         @RequestParam(required = false) String keyword) {
        RequestSupport.session();
        return ApiResult.ok(knowledgeService.documents(kbId, keyword));
    }
}
