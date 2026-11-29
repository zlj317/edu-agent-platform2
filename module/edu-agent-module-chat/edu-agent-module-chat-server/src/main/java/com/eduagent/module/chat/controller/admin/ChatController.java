package com.eduagent.module.chat.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.chat.controller.admin.vo.ChatStreamReqVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationCreatedRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationDetailRespVO;
import com.eduagent.module.chat.controller.admin.vo.ConversationSummaryRespVO;
import com.eduagent.module.chat.controller.admin.vo.CreateConversationReqVO;
import com.eduagent.module.chat.controller.admin.vo.FeedbackReqVO;
import com.eduagent.module.chat.controller.admin.vo.FeedbackRespVO;
import com.eduagent.module.chat.service.ChatService;
import com.eduagent.module.chat.service.bo.ChatRequestBO;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

import static com.eduagent.common.Maps.of;

/**
 * 对话工作台接口：会话管理、消息反馈与流式问答。
 *
 * <p>接口前缀与旧版完全一致：会话相关路径直接挂在 {@code /api/v1} 下；
 * 普通接口返回 {@code ApiResult<T>}，流式接口返回 {@code text/event-stream}，
 * 事件名依次为 meta / memory / plan / prompt / retrieval / tool / route / cache /
 * delta / citations / usage / done（异常时为 error）。</p>
 */
@RestController
@RequestMapping("/api/v1")
public class ChatController {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    /** SSE 超时（毫秒）。 */
    private static final long SSE_TIMEOUT = 300_000L;

    /** 默认 Agent ID。 */
    private static final String DEFAULT_AGENT_ID = "AG-01";

    /** 对话服务。 */
    private final ChatService chatService;

    /**
     * 构造函数，注入对话服务。
     *
     * @param chatService 对话服务
     */
    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * 查询当前用户的会话列表。
     *
     * @return 会话列表
     */
    @GetMapping("/conversations")
    public ApiResult<List<ConversationSummaryRespVO>> conversations() {
        Session session = RequestSupport.session();
        return ApiResult.ok(chatService.listConversations(session.tenantId(), session.userId()));
    }

    /**
     * 新建会话。
     *
     * @param body 可选请求体，可指定 agentId（默认 AG-01）与 title（默认“新会话”）
     * @return 新建会话
     */
    @PostMapping("/conversations")
    public ApiResult<ConversationCreatedRespVO> create(@RequestBody(required = false) CreateConversationReqVO body) {
        Session session = RequestSupport.session();
        String agentId = body == null || body.agentId() == null ? DEFAULT_AGENT_ID : body.agentId();
        String title = body == null || body.title() == null ? "新会话" : body.title();
        return ApiResult.ok(chatService.create(session.tenantId(), session.userId(), agentId, title));
    }

    /**
     * 查询会话详情（含消息与轨迹）。
     *
     * @param id 会话 ID
     * @return 会话详情
     */
    @GetMapping("/conversations/{id}")
    public ApiResult<ConversationDetailRespVO> detail(@PathVariable String id) {
        return ApiResult.ok(chatService.detail(id));
    }

    /**
     * 删除会话。
     *
     * @param id 会话 ID
     * @return 空成功响应
     */
    @DeleteMapping("/conversations/{id}")
    public ApiResult<Void> delete(@PathVariable String id) {
        chatService.delete(id);
        return ApiResult.ok();
    }

    /**
     * 对助手消息提交反馈。
     *
     * @param id   消息 ID
     * @param body 可选请求体，feedback 默认 up
     * @return 反馈回显
     */
    @PostMapping("/messages/{id}/feedback")
    public ApiResult<FeedbackRespVO> feedback(@PathVariable String id,
                                              @RequestBody(required = false) FeedbackReqVO body) {
        String feedback = body == null || body.feedback() == null ? "up" : body.feedback();
        return ApiResult.ok(chatService.feedback(id, feedback));
    }

    /**
     * 流式问答（SSE）。
     *
     * <p>在请求线程内完成鉴权与参数解析，随后用虚拟线程执行生成，逐事件推送；
     * 客户端断开时停止推送，异常时发送 error 事件后结束流。</p>
     *
     * @param body    请求体
     * @param request 原始请求，用于获取客户端 IP
     * @return SSE 发射器
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody(required = false) ChatStreamReqVO body, HttpServletRequest request) {
        Session session = RequestSupport.session();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        String agentId = body == null || body.agentId() == null ? DEFAULT_AGENT_ID : body.agentId();
        String question = body == null || body.question() == null ? "" : body.question();
        ChatRequestBO req = new ChatRequestBO(session.tenantId(), session.userId(), session.userName(),
                session.role(), body == null ? null : body.conversationId(), agentId,
                body == null ? null : body.modelId(), question, request.getRemoteAddr());
        Thread.startVirtualThread(() -> {
            try {
                chatService.stream(req, (name, data) -> {
                    try {
                        emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
                        return true;
                    } catch (Exception e) {
                        // 客户端关闭连接属正常情况，仅 debug 记录
                        log.debug("SSE client closed: {}", e.getMessage());
                        return false;
                    }
                });
                emitter.complete();
            } catch (Exception e) {
                log.warn("Chat stream failed", e);
                try {
                    emitter.send(SseEmitter.event().name("error")
                            .data(of("message", "生成失败：" + e.getMessage()), MediaType.APPLICATION_JSON));
                } catch (Exception ignored) {
                    // 客户端已断开
                }
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }
}
