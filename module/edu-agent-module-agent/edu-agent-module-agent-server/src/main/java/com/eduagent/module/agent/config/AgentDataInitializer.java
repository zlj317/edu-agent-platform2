package com.eduagent.module.agent.config;

import com.eduagent.module.agent.dal.dataobject.AgentDO;
import com.eduagent.module.agent.dal.dataobject.MemoryItemDO;
import com.eduagent.module.agent.dal.dataobject.PlatformModelDO;
import com.eduagent.module.agent.dal.dataobject.PlatformProviderDO;
import com.eduagent.module.agent.dal.dataobject.PromptTemplateDO;
import com.eduagent.module.agent.dal.dataobject.PromptVersionDO;
import com.eduagent.module.agent.dal.dataobject.ToolInfoDO;
import com.eduagent.module.agent.dal.dataobject.ToolInvocationDO;
import com.eduagent.module.agent.dal.mapper.AgentMapper;
import com.eduagent.module.agent.dal.mapper.MemoryItemMapper;
import com.eduagent.module.agent.dal.mapper.PlatformModelMapper;
import com.eduagent.module.agent.dal.mapper.PlatformProviderMapper;
import com.eduagent.module.agent.dal.mapper.PromptTemplateMapper;
import com.eduagent.module.agent.dal.mapper.PromptVersionMapper;
import com.eduagent.module.agent.dal.mapper.ToolInfoMapper;
import com.eduagent.module.agent.dal.mapper.ToolInvocationMapper;
import com.eduagent.module.agent.enums.KnowledgeBaseEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Agent 模块演示数据初始化器。
 *
 * <p>启动时逐表检查是否为空：为空则写入旧版硬编码的 Agent、Prompt、工具、记忆、模型与供应商数据，
 * 保证接口返回内容与迁移前一致；已存在数据时不做任何改动。</p>
 */
@Component
public class AgentDataInitializer implements ApplicationRunner {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(AgentDataInitializer.class);

    /** 分钟级时间格式。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 秒级时间格式。 */
    private static final DateTimeFormatter TS_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Agent Mapper。 */
    private final AgentMapper agentMapper;
    /** Prompt 模板 Mapper。 */
    private final PromptTemplateMapper promptTemplateMapper;
    /** Prompt 版本 Mapper。 */
    private final PromptVersionMapper promptVersionMapper;
    /** 工具 Mapper。 */
    private final ToolInfoMapper toolInfoMapper;
    /** 调用流水 Mapper。 */
    private final ToolInvocationMapper toolInvocationMapper;
    /** 记忆 Mapper。 */
    private final MemoryItemMapper memoryItemMapper;
    /** 模型 Mapper。 */
    private final PlatformModelMapper platformModelMapper;
    /** 供应商 Mapper。 */
    private final PlatformProviderMapper platformProviderMapper;

    /**
     * 构造函数，注入全部 Mapper。
     *
     * @param agentMapper          Agent Mapper
     * @param promptTemplateMapper Prompt 模板 Mapper
     * @param promptVersionMapper  Prompt 版本 Mapper
     * @param toolInfoMapper       工具 Mapper
     * @param toolInvocationMapper 调用流水 Mapper
     * @param memoryItemMapper     记忆 Mapper
     * @param platformModelMapper  模型 Mapper
     * @param platformProviderMapper 供应商 Mapper
     */
    public AgentDataInitializer(AgentMapper agentMapper, PromptTemplateMapper promptTemplateMapper,
                                PromptVersionMapper promptVersionMapper, ToolInfoMapper toolInfoMapper,
                                ToolInvocationMapper toolInvocationMapper, MemoryItemMapper memoryItemMapper,
                                PlatformModelMapper platformModelMapper,
                                PlatformProviderMapper platformProviderMapper) {
        this.agentMapper = agentMapper;
        this.promptTemplateMapper = promptTemplateMapper;
        this.promptVersionMapper = promptVersionMapper;
        this.toolInfoMapper = toolInfoMapper;
        this.toolInvocationMapper = toolInvocationMapper;
        this.memoryItemMapper = memoryItemMapper;
        this.platformModelMapper = platformModelMapper;
        this.platformProviderMapper = platformProviderMapper;
    }

    /**
     * 执行初始化：各表为空时分别写入演示数据。
     *
     * @param args 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // 初始化顺序：供应商/模型 → Prompt → 工具 → Agent → 记忆 → 调用流水
        if (isEmpty(platformProviderMapper.selectCount(null))) {
            initProviders();
        }
        if (isEmpty(platformModelMapper.selectCount(null))) {
            initModels();
        }
        if (isEmpty(promptTemplateMapper.selectCount(null))) {
            initPrompts();
        }
        if (isEmpty(toolInfoMapper.selectCount(null))) {
            initTools();
        }
        if (isEmpty(agentMapper.selectCount(null))) {
            initAgents();
        }
        if (isEmpty(memoryItemMapper.selectCount(null))) {
            initMemory();
        }
        if (isEmpty(toolInvocationMapper.selectCount(null))) {
            initInvocations();
        }
        log.info("Agent 演示数据检查完成：Agent {}、Prompt {}、版本 {}、工具 {}、记忆 {}、模型 {}、供应商 {}",
                agentMapper.selectCount(null), promptTemplateMapper.selectCount(null),
                promptVersionMapper.selectCount(null), toolInfoMapper.selectCount(null),
                memoryItemMapper.selectCount(null), platformModelMapper.selectCount(null),
                platformProviderMapper.selectCount(null));
    }

    /**
     * 判断计数是否为空。
     *
     * @param count 计数
     * @return 为空或零返回 true
     */
    private boolean isEmpty(Long count) {
        return count == null || count == 0;
    }

    // ------------------------------------------------------------ 供应商 / 模型

    /**
     * 写入 4 个供应商。
     */
    private void initProviders() {
        provider("PV-01", "私有化推理集群", "vLLM", "https://llm.edu.internal/v1", "校内机房", "健康",
                620, 0.12, 326, "qwen2.5-72b-instruct,qwen2.5-32b-instruct", 55);
        provider("PV-02", "DeepSeek 公有云", "OpenAI 兼容", "https://api.deepseek.com/v1", "华东", "健康",
                880, 0.31, 184, "deepseek-v3", 25);
        provider("PV-03", "Azure OpenAI", "Azure", "https://eduagent.openai.azure.com", "East Asia", "降级",
                1460, 2.8, 62, "gpt-4.1-mini", 12);
        provider("PV-04", "向量与重排服务", "Toolchain", "https://toolchain.edu.internal", "校内机房", "健康",
                86, 0.02, 412, "bge-m3,bge-reranker-v2-m3", 8);
    }

    /**
     * 构造并写入供应商。
     */
    private void provider(String id, String name, String type, String endpoint, String region, String status,
                          long latencyP95, double errorRate, int qps, String models, int weight) {
        PlatformProviderDO provider = new PlatformProviderDO();
        provider.setId(id);
        provider.setName(name);
        provider.setType(type);
        provider.setEndpoint(endpoint);
        provider.setRegion(region);
        provider.setStatus(status);
        provider.setLatencyP95(latencyP95);
        provider.setErrorRate(errorRate);
        provider.setQps(qps);
        provider.setModels(models);
        provider.setWeight(weight);
        platformProviderMapper.insert(provider);
    }

    /**
     * 写入 6 个模型。
     */
    private void initModels() {
        model("qwen2.5-72b-instruct", "Qwen2.5-72B-Instruct", "阿里通义", "chat", "私有化", 131072,
                0.004, 0.012, true, 45, 620, 326, 0.12, 8642, 18_420_000L, "健康", "PV-01",
                "教学答疑与出题主模型");
        model("deepseek-v3", "DeepSeek-V3", "深度求索", "chat", "公有云", 65536,
                0.002, 0.008, true, 30, 880, 184, 0.31, 6120, 12_860_000L, "健康", "PV-02",
                "仿真实训与长上下文场景");
        model("gpt-4.1-mini", "GPT-4.1-mini", "OpenAI", "chat", "公有云", 128000,
                0.003, 0.011, true, 15, 1460, 62, 2.8, 2180, 4_320_000L, "降级", "PV-03",
                "已触发熔断，权重降至 5%");
        model("qwen2.5-32b-instruct", "Qwen2.5-32B-Instruct", "阿里通义", "chat", "私有化", 32768,
                0.0015, 0.005, true, 10, 480, 146, 0.08, 3420, 5_640_000L, "健康", "PV-01",
                "安全问答与护理场景轻量模型");
        model("bge-m3", "BGE-M3", "BAAI", "embedding", "私有化", 8192,
                0.0002, 0.0, true, 0, 42, 512, 0.01, 28_420, 46_200_000L, "健康", "PV-04",
                "1024 维多语言向量，稠密 + 稀疏");
        model("bge-reranker-v2-m3", "BGE-Reranker-v2-M3", "BAAI", "rerank", "私有化", 8192,
                0.0001, 0.0, true, 0, 96, 386, 0.02, 16_840, 0L, "健康", "PV-04",
                "top-20 重排至 top-5");
    }

    /**
     * 构造并写入模型。
     */
    private void model(String id, String name, String vendor, String type, String deployment,
                       int contextWindow, double inputPrice, double outputPrice, boolean enabled,
                       int weight, long latencyP95, int qps, double errorRate, int todayCalls,
                       long todayTokens, String status, String providerId, String note) {
        PlatformModelDO model = new PlatformModelDO();
        model.setId(id);
        model.setName(name);
        model.setVendor(vendor);
        model.setType(type);
        model.setDeployment(deployment);
        model.setContextWindow(contextWindow);
        model.setInputPrice(inputPrice);
        model.setOutputPrice(outputPrice);
        model.setEnabled(enabled);
        model.setWeight(weight);
        model.setLatencyP95(latencyP95);
        model.setQps(qps);
        model.setErrorRate(errorRate);
        model.setTodayCalls(todayCalls);
        model.setTodayTokens(todayTokens);
        model.setStatus(status);
        model.setProviderId(providerId);
        model.setNote(note);
        platformModelMapper.insert(model);
    }

    // ------------------------------------------------------------ Prompt

    /**
     * 写入 5 个 Prompt 模板及其版本链。
     */
    private void initPrompts() {
        // P-01 教学助理：v9~v13 版本链，v13 处于 20% 灰度
        PromptTemplateDO p1 = template("P-01", "教学助理系统提示", "教学答疑", "周敏",
                "教学助理", "控制回答结构、引用编号与拒答边界，是教学场景的核心提示词。",
                "已发布", "v12", 93.5, 2.1, 2180, 0.874,
                "v13", 20, "按租户 + 用户哈希分流", "v12", true, 0.881);
        promptTemplateMapper.insert(p1);
        insertVersion("P-01", 1, "v9", "archived", "周敏", "2026-10-12 10:20",
                "初版结构：结论 + 步骤 + 引用", 0.812,
                content("教学助理", "回答学生的课程与实训问题", "先给结论，再给步骤", 5, false));
        insertVersion("P-01", 2, "v10", "archived", "周敏", "2026-10-28 15:40",
                "增加术语表与安全提示", 0.836,
                content("教学助理", "回答学生的课程与实训问题，涉及安全操作时必须先引用安全规范",
                        "先给结论，再给步骤", 5, false));
        insertVersion("P-01", 3, "v11", "archived", "周敏", "2026-11-08 09:15",
                "引用校验更严格，禁止无依据回答", 0.858,
                content("教学助理", "严格依据知识片段回答，禁止编造", "先给结论，再给步骤", 5, true));
        insertVersion("P-01", 4, "v12", "active", "周敏", "2026-11-18 14:30",
                "引用覆盖率提升至 93.5%，成为主版本", 0.874,
                content("教学助理", "严格依据知识片段回答，禁止编造，知识不足时明确拒答并建议咨询渠道",
                        "先给结论，再给步骤", 5, true));
        insertVersion("P-01", 5, "v13", "gray", "周敏", "2026-11-27 16:20",
                "增加鼓励性语言与学习建议，灰度 20%", 0.881,
                content("教学助理", "严格依据知识片段回答，禁止编造，知识不足时明确拒答并建议咨询渠道",
                        "先给结论，再给步骤", 6, true));

        // P-02 仿真实训教练：强调“先读状态再操作”，写操作必须 HITL
        PromptTemplateDO p2 = template("P-02", "仿真实训教练提示", "仿真实训", "陈立",
                "仿真实训教练", "先读设备状态再给操作指引，写操作必须请求人工确认。",
                "已发布", "v8", 88.6, 2.8, 2460, 0.842,
                null, 0, "未开启灰度", "v8", true, 0.842);
        promptTemplateMapper.insert(p2);
        insertVersion("P-02", 1, "v7", "archived", "陈立", "2026-10-22 11:00",
                "设备状态读取与步骤指引", 0.801,
                content("仿真实训教练", "根据设备实时状态给出下一步操作指引", "先读状态，再给步骤", 8, true));
        insertVersion("P-02", 2, "v8", "active", "陈立", "2026-11-20 09:30",
                "写操作 HITL 与安全回路提示", 0.842,
                content("仿真实训教练", "根据设备实时状态给出下一步操作指引，写操作必须请求教师确认，禁止建议短接安全回路",
                        "先读状态，再给步骤", 8, true));

        // P-03 出题评分：约束题型分布与 Rubric 逐项对齐
        PromptTemplateDO p3 = template("P-03", "出题与评分 Rubric", "出题评分", "周敏",
                "出题评分官", "约束题型分布、难度配比与评分量表逐项对齐。",
                "已发布", "v6", 76.4, 4.6, 3120, 0.828,
                "v7", 10, "按教师白名单分流", "v6", true, 0.828);
        promptTemplateMapper.insert(p3);
        insertVersion("P-03", 1, "v5", "archived", "周敏", "2026-10-30 10:00",
                "客观题生成模板", 0.790,
                content("出题评分官", "按教学大纲生成试题并按 Rubric 评分", "先列评分项，再给分值与依据", 4, false));
        insertVersion("P-03", 2, "v6", "active", "周敏", "2026-11-21 17:10",
                "增加操作题与安全考点，评分逐项对齐", 0.828,
                content("出题评分官", "按教学大纲生成试题并按 Rubric 逐项评分，操作题必须包含安全考点",
                        "先列评分项，再给分值与依据", 4, false));

        // P-04 无引用拒答：检索为空或相似度不足时统一拒答
        PromptTemplateDO p4 = template("P-04", "无引用拒答模板", "安全合规", "周敏",
                "安全官", "检索为空或相似度不足时的统一拒答话术，避免编造。",
                "已发布", "v3", 96.8, 1.2, 680, 0.902,
                null, 0, "未开启灰度", "v3", true, 0.902);
        promptTemplateMapper.insert(p4);
        insertVersion("P-04", 1, "v2", "archived", "周敏", "2026-10-18 13:20",
                "统一拒答话术", 0.876,
                content("安全官", "检索为空时拒答并给出人工渠道", "直接说明无依据，给出替代路径", 3, true));
        insertVersion("P-04", 2, "v3", "active", "周敏", "2026-11-16 10:40",
                "区分无命中与低相似度两种拒答", 0.902,
                content("安全官", "检索为空或相似度低于 0.35 时拒答，并给出人工渠道与安全提示",
                        "直接说明无依据，给出替代路径", 3, true));

        // P-05 教务查询：强制组织权限过滤与敏感字段脱敏
        PromptTemplateDO p5 = template("P-05", "教务数据查询提示", "教务管理", "沈舟",
                "教务助手", "自然语言转结构化查询，强制数据权限与敏感字段脱敏。",
                "已发布", "v4", 71.2, 3.4, 1740, 0.815,
                null, 0, "未开启灰度", "v4", true, 0.815);
        promptTemplateMapper.insert(p5);
        insertVersion("P-05", 1, "v3", "archived", "沈舟", "2026-10-25 09:00",
                "考勤查询模板", 0.782,
                content("教务助手", "将自然语言转换为教务查询并返回表格", "先确认口径，再给数据与图表", 4, false));
        insertVersion("P-05", 2, "v4", "active", "沈舟", "2026-11-19 11:25",
                "增加组织权限过滤与脱敏规则", 0.815,
                content("教务助手", "将自然语言转换为教务查询并返回表格，数据必须按组织权限过滤，敏感字段脱敏",
                        "先确认口径，再给数据与图表", 4, false));
    }

    /**
     * 构造 Prompt 模板 DO。
     */
    private PromptTemplateDO template(String id, String name, String scene, String owner,
                                      String agentName, String description, String status,
                                      String currentVersion, double citationCoverage, double dislikeRate,
                                      int avgTokens, double evalScore, String grayVersion, int grayPercent,
                                      String grayTarget, String grayWinner, boolean autoRollback,
                                      double grayEvalScore) {
        PromptTemplateDO template = new PromptTemplateDO();
        template.setId(id);
        template.setName(name);
        template.setScene(scene);
        template.setOwner(owner);
        template.setAgentName(agentName);
        template.setDescription(description);
        template.setStatus(status);
        template.setCurrentVersion(currentVersion);
        // 近 30 天调用量：与旧实现一致，用 ID 哈希模拟
        template.setUsage30d(12000 + Math.abs(id.hashCode() % 9000));
        template.setCitationCoverage(citationCoverage);
        template.setDislikeRate(dislikeRate);
        template.setAvgTokens(avgTokens);
        template.setEvalScore(evalScore);
        template.setGrayVersion(grayVersion);
        template.setGrayPercent(grayPercent);
        template.setGrayTarget(grayTarget);
        template.setGrayWinner(grayWinner);
        template.setGrayAutoRollback(autoRollback);
        template.setGrayEvalScore(grayEvalScore);
        template.setUpdatedAt("2026-11-27 16:20");
        template.setNacosKey("edu-agent/prompt/" + id.toLowerCase());
        template.setHotReloadSeconds(10);
        return template;
    }

    /**
     * 插入一条 Prompt 版本。
     */
    private void insertVersion(String promptId, int sort, String version, String status, String author,
                               String createdAt, String note, double evalScore, String content) {
        PromptVersionDO item = new PromptVersionDO();
        item.setId(promptId + "-" + version);
        item.setPromptId(promptId);
        item.setVersion(version);
        item.setStatus(status);
        item.setAuthor(author);
        item.setCreatedAt(createdAt);
        item.setNote(note);
        item.setEvalScore(evalScore);
        item.setContent(content);
        // 用版本号哈希模拟该版本平均 Token 数，与旧实现一致
        item.setTokens(620 + version.hashCode() % 180);
        item.setSort(sort);
        promptVersionMapper.insert(item);
    }

    /**
     * 生成版本提示词正文。
     *
     * @param role        角色名
     * @param instruction 任务说明
     * @param format      输出格式
     * @param maxSteps    步骤上限
     * @param refusal     是否启用拒答条款
     * @return 提示词正文
     */
    private String content(String role, String instruction, String format, int maxSteps, boolean refusal) {
        return """
                你是一名 %s，服务于 {tenant_name} 的 {domain} 教学场景。

                ## 任务
                %s

                ## 领域术语表
                {glossary}

                ## 可用知识（必须以引用编号作答，禁止编造）
                {context_blocks}

                ## 输出要求
                1. %s；步骤不超过 %d 步
                2. 每个关键结论后必须标注引用编号 [n]
                3. 涉及安全操作时，先引用安全规范再给出步骤
                %s

                ## 示例
                问：伺服电机复位失败怎么办？
                答：结论……步骤……依据 [1][2]

                ## 本轮输入
                {question}
                """.formatted(role, instruction, format, maxSteps,
                refusal ? "4. 知识不足时明确说明并建议咨询渠道，禁止编造" : "4. 输出保持简洁，避免重复");
    }

    // ------------------------------------------------------------ 工具

    /**
     * 写入 11 个 MCP 工具（含所属 Server 元数据）。
     */
    private void initTools() {
        tool(1, "simulation.get_device_state", "simulation.get_device_state", "读取设备实时状态", "simulation",
                "读取虚拟仿真实验中指定设备的实时状态（电压、转速、温度、故障码），用于判断学生操作是否正确。",
                "MCP-SIM", true, false, "student,teacher,operator,admin", 12480, 99.6, 186,
                "{\"type\":\"object\",\"properties\":{\"experimentId\":{\"type\":\"string\"},\"deviceId\":{\"type\":\"string\"}},\"required\":[\"experimentId\",\"deviceId\"]}");
        tool(2, "simulation.get_fault_code", "simulation.get_fault_code", "查询故障码释义", "simulation",
                "根据驱动器或设备返回的故障代码查询原因与处理建议，例如 AL.32、E-021。",
                "MCP-SIM", true, false, "student,teacher,operator,admin", 8640, 99.8, 92,
                "{\"type\":\"object\",\"properties\":{\"code\":{\"type\":\"string\"}},\"required\":[\"code\"]}");
        tool(3, "simulation.reset_device", "simulation.reset_device", "复位仿真设备", "simulation",
                "对指定设备执行受控复位。属于写操作，必须经教师或运维人工确认后执行。",
                "MCP-SIM", false, true, "teacher,operator,admin", 1260, 98.2, 420,
                "{\"type\":\"object\",\"properties\":{\"experimentId\":{\"type\":\"string\"},\"deviceId\":{\"type\":\"string\"},\"reason\":{\"type\":\"string\"}},\"required\":[\"experimentId\",\"deviceId\"]}");
        tool(4, "academic.query_attendance", "academic.query_attendance", "查询实训课出勤", "academic",
                "查询指定课程或班级的实训课出勤率、缺勤名单与趋势，数据按组织权限过滤。",
                "MCP-ACADEMIC", true, false, "teacher,operator,admin", 3820, 99.1, 320,
                "{\"type\":\"object\",\"properties\":{\"courseId\":{\"type\":\"string\"},\"classId\":{\"type\":\"string\"}},\"required\":[\"courseId\"]}");
        tool(5, "academic.query_grade", "academic.query_grade", "查询实训成绩", "academic",
                "查询学生实训课程成绩构成与排名，仅教师与教务可查看他人成绩。",
                "MCP-ACADEMIC", true, false, "teacher,operator,admin", 1460, 99.4, 280,
                "{\"type\":\"object\",\"properties\":{\"studentId\":{\"type\":\"string\"},\"courseId\":{\"type\":\"string\"}},\"required\":[\"studentId\"]}");
        tool(6, "exam.generate_items", "exam.generate_items", "生成实训试题", "exam",
                "按教学大纲与难度分布批量生成客观题与操作题，返回题干、答案与评分要点。",
                "MCP-EXAM", false, true, "teacher,operator,admin", 1620, 98.4, 640,
                "{\"type\":\"object\",\"properties\":{\"courseId\":{\"type\":\"string\"},\"count\":{\"type\":\"integer\"},\"difficulty\":{\"type\":\"string\"}},\"required\":[\"courseId\",\"count\"]}");
        tool(7, "exam.grade_answer", "exam.grade_answer", "主观题评分", "exam",
                "依据评分量表对主观题分项评分并生成评语，结果写入成绩系统前需教师确认。",
                "MCP-EXAM", false, true, "teacher,operator,admin", 540, 97.8, 880,
                "{\"type\":\"object\",\"properties\":{\"rubricId\":{\"type\":\"string\"},\"answer\":{\"type\":\"string\"}},\"required\":[\"rubricId\",\"answer\"]}");
        tool(8, "knowledge.search", "knowledge.search", "知识库混合检索", "knowledge",
                "在指定知识库中执行向量 + BM25 混合检索，返回带页码与标题路径的引用片段。",
                "MCP-KB", true, false, "student,teacher,operator,admin", 24680, 99.9, 96,
                "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"},\"kbIds\":{\"type\":\"array\",\"items\":{\"type\":\"string\"}},\"topK\":{\"type\":\"integer\"}},\"required\":[\"query\"]}");
        tool(9, "knowledge.get_document", "knowledge.get_document", "读取文档原文", "knowledge",
                "按文档 ID 返回原文分块与页码，用于引用跳转与浏览器内预览。",
                "MCP-KB", true, false, "student,teacher,operator,admin", 5680, 99.9, 74,
                "{\"type\":\"object\",\"properties\":{\"docId\":{\"type\":\"string\"}},\"required\":[\"docId\"]}");
        tool(10, "student.get_profile", "student.get_profile", "读取学生画像", "student",
                "读取当前学生的课程、薄弱知识点与学习偏好，用于个性化讲解。",
                "MCP-ACADEMIC", true, false, "student,teacher,operator,admin", 6420, 99.7, 110,
                "{\"type\":\"object\",\"properties\":{\"studentId\":{\"type\":\"string\"}}}");
        tool(11, "ops.create_ticket", "ops.create_ticket", "创建设备报修工单", "ops",
                "为故障设备创建运维工单并通知值班人员，属于写操作，需人工确认。",
                "MCP-OPS", false, true, "teacher,operator,admin", 86, 96.5, 1180,
                "{\"type\":\"object\",\"properties\":{\"deviceId\":{\"type\":\"string\"},\"description\":{\"type\":\"string\"}},\"required\":[\"deviceId\"]}");
    }

    /**
     * 构造并写入工具（Server 元数据按 serverId 自动补全）。
     */
    private void tool(int sort, String id, String name, String displayName, String category,
                      String description, String serverId, boolean readOnly, boolean requiresApproval,
                      String allowedRoles, long invocations24h, double successRate, long avgLatencyMs,
                      String inputSchema) {
        ServerMeta meta = serverMeta(serverId);
        ToolInfoDO tool = new ToolInfoDO();
        tool.setId(id);
        tool.setName(name);
        tool.setDisplayName(displayName);
        tool.setCategory(category);
        tool.setDescription(description);
        tool.setServerId(serverId);
        tool.setServerName(meta.name());
        tool.setReadOnly(readOnly);
        tool.setRequiresApproval(requiresApproval);
        tool.setEnabled(true);
        tool.setAllowedRoles(allowedRoles);
        tool.setInvocations24h(invocations24h);
        tool.setSuccessRate(successRate);
        tool.setAvgLatencyMs(avgLatencyMs);
        tool.setVersion("v1.3.0");
        tool.setInputSchema(inputSchema);
        tool.setSort(sort);
        tool.setUpdatedAt("2026-11-27 12:00");
        tool.setServerType(meta.type());
        tool.setServerTransport(meta.transport());
        tool.setServerVersion(meta.version());
        tool.setServerUrl(meta.url());
        tool.setServerStatus(meta.status());
        tool.setServerOwner(meta.owner());
        tool.setServerDescription(meta.description());
        tool.setServerLatencyP95(meta.latencyP95());
        tool.setServerUpdatedAt(meta.updatedAt());
        toolInfoMapper.insert(tool);
    }

    /**
     * 查询 MCP Server 元数据。
     *
     * @param serverId Server ID
     * @return Server 元数据
     */
    private ServerMeta serverMeta(String serverId) {
        return switch (serverId) {
            case "MCP-SIM" -> new ServerMeta("仿真设备网关", "原生 MCP Server", "SSE", "v2.4.1",
                    "https://mcp.edu.internal/simulation", "健康", 186, "仿真平台组", "2026-11-27 18:00",
                    "对接虚拟仿真平台，读取设备实时状态与故障码，执行受控复位。");
            case "MCP-ACADEMIC" -> new ServerMeta("教务系统适配器", "HTTP → MCP 零代码", "Streamable HTTP",
                    "v1.8.0", "https://mcp.edu.internal/academic", "健康", 320, "教务信息科",
                    "2026-11-26 09:30", "通过配置化映射将既有教务 HTTP API 转为 MCP 工具，存量系统零改造。");
            case "MCP-EXAM" -> new ServerMeta("题库与评分服务", "原生 MCP Server", "SSE", "v3.1.2",
                    "https://mcp.edu.internal/exam", "健康", 640, "题库中心", "2026-11-25 14:20",
                    "按大纲生成试题、按 Rubric 对主观题分项评分，写操作需教师确认。");
            case "MCP-KB" -> new ServerMeta("知识检索服务", "原生 MCP Server", "Streaming HTTP", "v2.0.6",
                    "https://mcp.edu.internal/knowledge", "健康", 96, "知识工程组", "2026-11-28 08:10",
                    "混合检索与原文读取，支持知识库版本过滤与引用元数据。");
            case "MCP-OPS" -> new ServerMeta("运维工单", "HTTP → MCP 零代码", "Streamable HTTP", "v1.2.0",
                    "https://mcp.edu.internal/ops", "降级", 1180, "运维中心", "2026-11-28 10:40",
                    "设备故障报修与工单创建，依赖的 OA 系统响应偏慢。");
            default -> new ServerMeta(serverId, "", "", "", "", "", 0L, "", "", "");
        };
    }

    /**
     * MCP Server 元数据。
     */
    private record ServerMeta(String name, String type, String transport, String version, String url,
                              String status, long latencyP95, String owner, String updatedAt,
                              String description) {
    }

    // ------------------------------------------------------------ Agent

    /**
     * 写入 6 个 Agent。
     */
    private void initAgents() {
        agent("AG-01", "教学助理", "teaching-assistant", "教学答疑",
                "基于教材与实验指导书回答课程问题，强制引用溯源，无依据时拒答并引导人工答疑。",
                "qwen2.5-72b-instruct", "P-01", "KB-01,KB-02,KB-03",
                "knowledge.search,student.get_profile,knowledge.get_document",
                "已发布", "v12", "周敏", 0.3, 6, 4286, 96.2, 93.5, 860,
                "RAG,引用溯源,多轮对话", "2026-11-27 16:20");
        agent("AG-02", "仿真实训教练", "simulation-coach", "仿真实训",
                "读取虚拟仿真设备状态与故障码，给出下一步操作指引，写操作经教师确认后执行。",
                "deepseek-v3", "P-02", "KB-02,KB-04",
                "simulation.get_device_state,simulation.get_fault_code,simulation.reset_device,knowledge.search",
                "已发布", "v8", "陈立", 0.2, 8, 3104, 94.8, 88.6, 1120,
                "MCP,仿真设备,HITL", "2026-11-26 10:12");
        agent("AG-03", "出题评分官", "exam-officer", "出题评分",
                "依据教学大纲与 Rubric 批量生成试题，对主观题分项评分并给出可追溯的评语。",
                "qwen2.5-72b-instruct", "P-03", "KB-01",
                "exam.generate_items,exam.grade_answer",
                "已发布", "v6", "周敏", 0.4, 4, 1862, 92.1, 76.4, 1640,
                "微调,Rubric,批量", "2026-11-25 09:40");
        agent("AG-04", "教务数据助手", "academic-assistant", "教务管理",
                "自然语言查询考勤、成绩与课时数据，返回结构化表格与图表，数据权限按组织过滤。",
                "gpt-4.1-mini", "P-05", "KB-05",
                "academic.query_attendance,academic.query_grade",
                "已发布", "v4", "沈舟", 0.1, 5, 842, 98.0, 71.2, 640,
                "工具调用,数据权限", "2026-11-24 14:05");
        agent("AG-05", "实验安全官", "safety-officer", "安全合规",
                "危化品与实验室安全问答，命中高风险操作时强制引用规范条款并推送至安全员。",
                "qwen2.5-32b-instruct", "P-04", "KB-04,KB-05",
                "knowledge.search,ops.create_ticket",
                "已发布", "v3", "周敏", 0.1, 4, 621, 97.5, 96.8, 520,
                "安全,拒答策略", "2026-11-23 11:35");
        agent("AG-06", "护理实训助教", "nursing-assistant", "护理实训",
                "静脉输液、无菌操作等护理实训的步骤讲解与评分要点提示，术语遵循护理学院词表。",
                "qwen2.5-32b-instruct", "P-01", "KB-03",
                "knowledge.search,knowledge.get_document",
                "灰度中", "v2", "顾雯", 0.3, 5, 478, 95.1, 94.2, 790,
                "护理,评分量表", "2026-11-28 08:50");
    }

    /**
     * 构造并写入 Agent。
     */
    private void agent(String id, String name, String code, String scene, String description,
                       String modelId, String promptId, String kbIds, String toolIds, String status,
                       String version, String owner, double temperature, int maxSteps, int todaySessions,
                       double satisfaction, double citationCoverage, int avgLatencyMs, String tags,
                       String updatedAt) {
        AgentDO agent = new AgentDO();
        agent.setId(id);
        agent.setName(name);
        agent.setCode(code);
        agent.setScene(scene);
        agent.setDescription(description);
        agent.setModelId(modelId);
        agent.setPromptId(promptId);
        agent.setKbIds(kbIds);
        // 知识库名称在初始化时按枚举落库，接口直接读取
        agent.setKbNames(String.join(",", java.util.Arrays.stream(kbIds.split(","))
                .map(KnowledgeBaseEnum::nameOf).toList()));
        agent.setToolIds(toolIds);
        agent.setStatus(status);
        agent.setVersion(version);
        agent.setOwner(owner);
        agent.setTemperature(temperature);
        agent.setMaxSteps(maxSteps);
        agent.setTodaySessions(todaySessions);
        agent.setSatisfaction(satisfaction);
        agent.setCitationCoverage(citationCoverage);
        agent.setAvgLatencyMs(avgLatencyMs);
        agent.setTags(tags);
        agent.setUpdatedAt(updatedAt);
        agentMapper.insert(agent);
    }

    // ------------------------------------------------------------ 记忆

    /**
     * 写入 10 条演示记忆，覆盖三层记忆与一条冲突记录。
     */
    private void initMemory() {
        String now = LocalDateTime.now().format(TS);
        memory("MEM-001", "T-1001", "U-1001", "长期记忆", "学习偏好",
                "偏好步骤化讲解，先给结论再列操作步骤，配合示意图理解。", 0.94, "ACTIVE",
                now, "2027-05-28", 18);
        memory("MEM-002", "T-1001", "U-1001", "长期记忆", "薄弱知识点",
                "伺服电机编码器信号与屏蔽接地容易混淆，需要结合故障码强化练习。", 0.89, "ACTIVE",
                now, "2027-05-28", 12);
        memory("MEM-003", "T-1001", "U-1001", "长期记忆", "课程",
                "本学期主修《机电一体化实训》，任课教师陈立，每周四下午 2 节。", 0.98, "ACTIVE",
                now, "2027-01-20", 26);
        memory("MEM-004", "T-1001", "U-1001", "长期记忆", "学习目标",
                "计划在本学期通过中级电工证考试，重点关注电气安全与 PLC 调试。", 0.84, "ACTIVE",
                now, "2027-02-01", 9);
        memory("MEM-005", "T-1001", "U-1001", "情景记忆", "上次实验",
                "实验四：伺服电机复位连续三次失败，最终定位为编码器电缆屏蔽层破损。", 0.92, "ACTIVE",
                LocalDateTime.now().minusDays(2).format(TS), "2026-12-28", 5);
        memory("MEM-006", "T-1001", "U-1001", "情景记忆", "上次咨询",
                "咨询数控机床对刀与刀补输入，Agent 提供了 SOP 与演示视频链接。", 0.87, "ACTIVE",
                LocalDateTime.now().minusDays(5).format(TS), "2026-12-23", 3);
        memory("MEM-007", "T-1001", "U-1001", "工作记忆", "当前会话",
                "本轮聚焦 AL.32 过载报警的排查与复位操作。", 0.76, "ACTIVE",
                now, "2026-11-29", 1);
        memory("MEM-008", "T-1001", "U-1001", "长期记忆", "班级",
                "机电 2302（旧记录），与当前教务系统班级机电 2301 冲突，待确认。", 0.68, "CONFLICTED",
                LocalDateTime.now().minusDays(9).format(TS), "2027-05-28", 2);
        memory("MEM-009", "T-1001", "U-1002", "长期记忆", "教学偏好",
                "出题时偏好中等难度、包含安全操作考点的题目。", 0.91, "ACTIVE",
                now, "2027-05-28", 14);
        memory("MEM-010", "T-1001", "U-1002", "情景记忆", "上次批改",
                "批改机电 2301 实训报告 46 份，平均分 82.4，集中问题为数据分析不充分。", 0.88, "ACTIVE",
                LocalDateTime.now().minusDays(1).format(TS), "2026-12-27", 6);
    }

    /**
     * 构造并写入记忆条目。
     */
    private void memory(String id, String tenantId, String userId, String type, String key,
                        String content, double confidence, String status, String createdAt,
                        String expiresAt, int useCount) {
        MemoryItemDO item = new MemoryItemDO();
        item.setId(id);
        item.setTenantId(tenantId);
        item.setUserId(userId);
        item.setType(type);
        item.setMemKey(key);
        item.setContent(content);
        item.setConfidence(confidence);
        item.setStatus(status);
        item.setCreatedAt(createdAt);
        item.setExpiresAt(expiresAt);
        item.setUseCount(useCount);
        memoryItemMapper.insert(item);
    }

    // ------------------------------------------------------------ 调用流水

    /**
     * 写入 8 条调用流水样例，时间按 7 分钟递减。
     */
    private void initInvocations() {
        String[][] rows = {
                {"simulation.get_device_state", "陈立", "成功", "186", "DCS-301 状态读取：转速 0，故障码 AL.32"},
                {"knowledge.search", "林晓", "成功", "94", "查询“伺服电机复位失败”，命中 5 条"},
                {"academic.query_attendance", "陈立", "成功", "312", "机电 2301 出勤率 94.2%"},
                {"exam.grade_answer", "周敏", "待确认", "0", "等待教师确认评分结果"},
                {"simulation.reset_device", "林晓", "被拦截", "12", "学生角色无写操作权限"},
                {"knowledge.get_document", "林晓", "成功", "66", "打开《伺服电机复位故障排查手册》"},
                {"student.get_profile", "林晓", "成功", "108", "读取画像：薄弱点 编码器信号"},
                {"ops.create_ticket", "陈立", "成功", "980", "工单 WO-20261128-01 已创建"}
        };
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < rows.length; i++) {
            ToolInvocationDO invocation = new ToolInvocationDO();
            invocation.setId("INV-" + (1000 + i));
            invocation.setToolId(rows[i][0]);
            invocation.setToolName(rows[i][0]);
            invocation.setActor(rows[i][1]);
            invocation.setStatus(rows[i][2]);
            invocation.setDurationMs(Long.parseLong(rows[i][3]));
            invocation.setSummary(rows[i][4]);
            invocation.setCreatedAt(now.minusMinutes(i * 7L).format(TS_SECONDS));
            invocation.setSource(i % 2 == 0 ? "Agent 运行时" : "控制台调试");
            toolInvocationMapper.insert(invocation);
        }
    }
}
