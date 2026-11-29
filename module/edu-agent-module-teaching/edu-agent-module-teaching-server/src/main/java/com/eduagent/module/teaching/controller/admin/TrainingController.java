package com.eduagent.module.teaching.controller.admin;

import com.eduagent.common.ApiResult;
import com.eduagent.framework.security.Session;
import com.eduagent.framework.web.RequestSupport;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateReqVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingEvaluateRespVO;
import com.eduagent.module.teaching.controller.admin.vo.TrainingScenariosRespVO;
import com.eduagent.module.teaching.service.TrainingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 实训陪练接口：实训场景列表与陪练评分。
 *
 * <p>接口前缀与旧版完全一致：{@code /api/v1/training}。</p>
 */
@RestController
@RequestMapping("/api/v1/training")
public class TrainingController {

    /** 实训服务。 */
    private final TrainingService trainingService;

    /**
     * 构造函数，注入实训服务。
     *
     * @param trainingService 实训服务
     */
    public TrainingController(TrainingService trainingService) {
        this.trainingService = trainingService;
    }

    /**
     * 查询实训场景列表。
     *
     * @return 场景数据
     */
    @GetMapping("/scenarios")
    public ApiResult<TrainingScenariosRespVO> scenarios() {
        RequestSupport.session();
        return ApiResult.ok(trainingService.scenarios());
    }

    /**
     * 对实训过程进行评分并落库。
     *
     * @param body 可选请求体，含对话轮次与场景 ID
     * @return 评分结果
     */
    @PostMapping("/evaluate")
    public ApiResult<TrainingEvaluateRespVO> evaluate(@RequestBody(required = false) TrainingEvaluateReqVO body) {
        Session session = RequestSupport.session();
        return ApiResult.ok(trainingService.evaluate(body, session.userName()));
    }
}
