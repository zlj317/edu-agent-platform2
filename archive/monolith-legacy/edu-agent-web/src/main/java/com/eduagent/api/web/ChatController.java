package com.eduagent.api.web;

import com.eduagent.api.security.Session;
import com.eduagent.common.ApiResult;
import com.eduagent.kernel.chat.ChatService;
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
import java.util.Map;

import static com.eduagent.common.Maps.of;

/**
 * 对话工作台接口分组：会话管理、消息反馈与流式问答。
 *
 * <p>接口前缀：{@code /api/v1}（会话与消息相关路径直接挂在根下）。</p>
 * <p>鉴权要求：全部接口需登录（Bearer Token），并基于会话中的租户/用户做数据隔离。
 * 注意 SSE 流式接口在虚拟线程中执行，鉴权信息只取自请求线程的会话。</p>
 * <p>返回结构约定：普通接口返回 {@code ApiResult<T>}；流式接口返回 {@code text/event-stream}，
 * 事件名区分阶段（如 token / error），数据体为 JSON。</p>
 */
@RestController
@RequestMapping("/api/v1")
public class ChatController {

    /** 日志记录器，用于记录 SSE 客户端断开与流式生成异常。 */
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    /** 对话服务，负责会话 CRUD、反馈记录与流式生成。 */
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
     * 查询当前用户在当前租户下的会话列表。
     *
     * @return 会话列表
     */
    @GetMapping("/conversations")
    public ApiResult<List<Map<String, Object>>> conversations() {
        // 以会话中的租户 + 用户为隔离维度查询
        Session session = RequestSupport.session();
        return ApiResult.ok(chatService.listConversations(session.tenantId(), session.userId()));
    }

    /**
     * 新建会话。
     *
     * @param body 可选请求体，可指定 agentId（默认 AG-01）与 title（默认“新会话”）
     * @return 新建的会话信息
     */
    @PostMapping("/conversations")
    public ApiResult<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body) {
        // 会话归属取当前用户，Agent 与标题支持请求体覆盖
        Session session = RequestSupport.session();
        return ApiResult.ok(chatService.create(session.tenantId(), session.userId(),
                RequestSupport.str(body, "agentId", "AG-01"), RequestSupport.str(body, "title", "新会话")));
    }

    /**
     * 查询会话详情（含消息列表）。
     *
     * @param id 会话 ID
     * @return 会话详情
     */
    @GetMapping("/conversations/{id}")
    public ApiResult<Map<String, Object>> detail(@PathVariable String id) {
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
        // 执行删除后返回统一成功响应
        chatService.delete(id);
        return ApiResult.ok();
    }

    /**
     * 对某条助手消息提交反馈（点赞/点踩）。
     *
     * @param id   消息 ID
     * @param body 请求体，读取 feedback 字段（默认 "up"）
     * @return 更新后的消息反馈信息
     */
    @PostMapping("/messages/{id}/feedback")
    public ApiResult<Map<String, Object>> feedback(@PathVariable String id,
                                                   @RequestBody Map<String, Object> body) {
        // 记录反馈时带上租户与操作人，便于审计与统计
        Session session = RequestSupport.session();
        return ApiResult.ok(chatService.feedback(id, RequestSupport.str(body, "feedback", "up"),
                session.tenantId(), session.userName()));
    }

    /**
     * 流式问答（SSE）：以 Server-Sent Events 逐步推送生成内容。
     *
     * <p>流程：在请求线程内完成鉴权与参数解析，随后用虚拟线程执行生成，
     * 回调中逐条推送事件；客户端断开时停止推送；异常时发送 error 事件并结束流。</p>
     *
     * @param body    请求体，含 conversationId、agentId、modelId、question
     * @param request 原始请求，用于获取客户端 IP
     * @return SSE 发射器（超时 5 分钟）
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        // 在请求线程内完成鉴权与参数读取，避免虚拟线程中丢失 ThreadLocal 会话
        Session session = RequestSupport.session();
        // SSE 连接超时设置为 300000 毫秒（5 分钟），覆盖长回答场景
        SseEmitter emitter = new SseEmitter(300_000L);
        // 组装一次问答所需的全部上下文参数
        ChatService.ChatRequest req = new ChatService.ChatRequest(session.tenantId(), session.userId(),
                session.userName(), session.role(),
                RequestSupport.str(body, "conversationId", null),
                RequestSupport.str(body, "agentId", "AG-01"),
                RequestSupport.str(body, "modelId", null),
                RequestSupport.str(body, "question", ""),
                request.getRemoteAddr());
        // 使用虚拟线程执行生成，避免占用容器工作线程
        Thread.startVirtualThread(() -> {
            try {
                // 逐事件推送：回调返回 false 表示客户端已断开，服务端随之停止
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
                // 正常生成结束，关闭 SSE 流
                emitter.complete();
            } catch (Exception e) {
                // 生成异常：记录告警，尽力推送 error 事件后以错误结束流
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
