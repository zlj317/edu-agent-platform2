package com.eduagent.micro.govern.config;

import com.eduagent.module.chat.api.TraceApi;
import com.eduagent.module.chat.api.TraceDTO;
import com.eduagent.module.chat.controller.admin.vo.TraceOverviewRespVO;
import com.eduagent.module.chat.controller.admin.vo.TraceStepRespVO;
import com.eduagent.module.chat.service.TraceQueryService;
import com.eduagent.module.chat.service.impl.TraceQueryServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.List;

/**
 * 治理域链路查询装配：优先通过 Feign 调用 chat 服务，失败回退本地 trace 表。
 *
 * <p>本配置提供一个 {@link Primary} 的 {@link TraceQueryService} 实现，
 * 治理模块原有的 {@code TraceQueryManager} 无需改动即可走跨服务调用；
 * 当 chat 服务不可用或返回空数据时，自动回退到同库直读的本地实现。</p>
 */
@Configuration(proxyBeanMethods = false)
public class GovernTraceFeignConfiguration {

    /**
     * 注册 Feign 优先的链路查询服务。
     *
     * @param traceApi Feign 链路客户端
     * @param local    本地链路查询实现（回退用）
     * @return 链路查询服务
     */
    @Bean
    @Primary
    public TraceQueryService feignTraceQueryService(TraceApi traceApi, TraceQueryServiceImpl local) {
        return new FeignTraceQueryService(traceApi, local);
    }

    /**
     * Feign 优先、本地回退的链路查询实现。
     */
    private static final class FeignTraceQueryService implements TraceQueryService {

        /** 日志记录器。 */
        private static final Logger LOG = LoggerFactory.getLogger(FeignTraceQueryService.class);

        /** Feign 客户端。 */
        private final TraceApi traceApi;

        /** 本地回退实现。 */
        private final TraceQueryServiceImpl local;

        /**
         * 构造函数。
         *
         * @param traceApi Feign 客户端
         * @param local    本地实现
         */
        private FeignTraceQueryService(TraceApi traceApi, TraceQueryServiceImpl local) {
            this.traceApi = traceApi;
            this.local = local;
        }

        /**
         * 优先调用 chat 服务查询链路，失败回退本地。
         *
         * @param limit 链路数上限
         * @return 链路概览列表
         */
        @Override
        public List<TraceOverviewRespVO> recentTraces(int limit) {
            try {
                List<TraceDTO> traces = traceApi.recentTraces(limit);
                if (traces != null && !traces.isEmpty()) {
                    return traces.stream().map(FeignTraceQueryService::toOverview).toList();
                }
            } catch (Exception e) {
                LOG.warn("Feign 调用 chat 链路查询失败，回退本地 trace 表：{}", e.getMessage());
            }
            return local.recentTraces(limit);
        }

        /**
         * 步骤明细仍使用本地查询，chat 内部接口只暴露概览。
         *
         * @param traceId 链路 ID
         * @return 步骤列表
         */
        @Override
        public List<TraceStepRespVO> traceDetail(String traceId) {
            return local.traceDetail(traceId);
        }

        /**
         * DTO 转换为治理侧使用的概览 VO。
         *
         * @param dto 链路 DTO
         * @return 链路概览
         */
        private static TraceOverviewRespVO toOverview(TraceDTO dto) {
            int stepCount = dto.steps() == null ? 0 : dto.steps().size();
            List<String> types = dto.types() == null ? List.of() : dto.types();
            return new TraceOverviewRespVO(dto.traceId(), dto.conversationId(), dto.startedAt(),
                    dto.durationMs(), stepCount, dto.status(), dto.entry(), types);
        }
    }
}
