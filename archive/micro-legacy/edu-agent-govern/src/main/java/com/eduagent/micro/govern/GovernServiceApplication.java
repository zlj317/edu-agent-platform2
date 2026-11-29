package com.eduagent.micro.govern;

import com.eduagent.api.HealthController;
import com.eduagent.api.web.AssessmentController;
import com.eduagent.api.web.AuditController;
import com.eduagent.api.web.CostController;
import com.eduagent.api.web.DashboardController;
import com.eduagent.api.web.EvalController;
import com.eduagent.api.web.LearningController;
import com.eduagent.api.web.LearningPathController;
import com.eduagent.api.web.LessonController;
import com.eduagent.api.web.ObservabilityController;
import com.eduagent.api.web.SystemController;
import com.eduagent.api.web.TrainingController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * 治理服务：评测、成本、审计、可观测性与系统管理。
 *
 * <p>职责：微服务版中体量最大的领域服务，承载看板、评测、成本、审计、
 * 可观测性、系统管理以及教学业务（学习/训练/课程/测评/路径）等接口，
 * 默认监听 9085 端口；网关在无前缀命中时也回落到本服务。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.eduagent.kernel", "com.eduagent.datasource",
        "com.eduagent.api.config", "com.eduagent.api.security"
})
// 注册治理域全部控制器（含教学业务）+ 健康检查控制器
@Import({DashboardController.class, EvalController.class, CostController.class,
        AuditController.class, ObservabilityController.class, SystemController.class,
        LearningController.class, TrainingController.class,
        LessonController.class, AssessmentController.class, LearningPathController.class,
        HealthController.class})
public class GovernServiceApplication {

    /**
     * 治理服务启动入口。
     *
     * @param args 命令行参数，可覆盖 application.yml 中的配置项
     */
    public static void main(String[] args) {
        // 启动 Spring Boot 容器并监听 9085 端口
        SpringApplication.run(GovernServiceApplication.class, args);
    }
}
