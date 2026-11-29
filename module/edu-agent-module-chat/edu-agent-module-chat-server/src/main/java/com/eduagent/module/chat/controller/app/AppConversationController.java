package com.eduagent.module.chat.controller.app;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.service.ConversationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 会话 App 端接口：面向登录用户查询自己的会话列表与详情。
 *
 * <p>租户与用户取自当前会话，禁止跨用户读取。</p>
 */
@RestController
@RequestMapping("/api/v1/app/conversations")
public class AppConversationController {

    /** 会话服务。 */
    private final ConversationService conversationService;

    /**
     * 构造函数。
     *
     * @param conversationService 会话服务
     */
    public AppConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    /**
     * 查询当前用户的会话列表。
     *
     * @return 会话概要列表
     */
    @GetMapping
    public ApiResult<List<ConversationSummaryRespVO>> list() {
        Session session = RequestSupport.session();
        return ApiResult.ok(conversationService.list(session.tenantId(), session.userId()));
    }

    /**
     * 查询会话详情。
     *
     * @param id 会话 ID
     * @return 会话详情
     */
    @GetMapping("/{id}")
    public ApiResult<ConversationDetailRespVO> detail(@PathVariable String id) {
        RequestSupport.session();
        return ApiResult.ok(conversationService.detail(id));
    }
}
