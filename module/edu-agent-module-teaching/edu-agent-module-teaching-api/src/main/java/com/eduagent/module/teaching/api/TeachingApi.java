package com.eduagent.module.teaching.api;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 教学域内部服务契约。
 *
 * <p>供看板与治理服务聚合学情概览，避免直接读取教学库。</p>
 */
@FeignClient(name = "edu-agent-teaching", path = "/internal")
public interface TeachingApi {

    /**
     * 查询学情概览。
     *
     * @return 学情概览
     */
    @GetMapping("/learning/overview")
    LearningOverviewDTO learningOverview();
}
