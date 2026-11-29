package com.eduagent.kernel.catalog;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 平台基础资源目录：租户、用户、Agent Profile、模型与供应商。
 * <p>
 * 在平台中的位置：Kernel 层的“只读共享数据源”，被 Agent / Chat / Billing / Dashboard / Eval 等
 * 服务注入，用于查询租户配额、用户身份、Agent 配置、模型价格与供应商健康状态。
 * 依赖：无外部端口依赖，仅使用 Spring 的 {@code @PostConstruct} 在启动时装载演示数据。
 * 关键规则：演示环境使用内存目录（可被上层服务就地修改 Map），生产环境对应
 * tenant / user / agent_profile / model_provider 表。
 */
@Component
public class PlatformCatalog {

    /** 租户目录：含套餐、组织、人数、Token 配额与用量、月预算等计费维度。 */
    public final List<Map<String, Object>> tenants = new ArrayList<>();
    /** 用户目录：演示账号（student / teacher / operator / admin）及其所属租户与组织。 */
    public final List<Map<String, Object>> users = new ArrayList<>();
    /** Agent Profile 目录：场景、模型、Prompt、知识库、工具、版本与运行指标。 */
    public final List<Map<String, Object>> agents = new ArrayList<>();
    /** 模型目录：上下文窗口、输入/输出单价（元/千 Token）、权重、健康状态等。 */
    public final List<Map<String, Object>> models = new ArrayList<>();
    /** 供应商目录：vLLM / 公有云 / Azure / 工具链服务的端点、延迟与错误率。 */
    public final List<Map<String, Object>> providers = new ArrayList<>();

    /**
     * 启动时装载演示目录数据。
     * <p>顺序上先租户与用户，再 Agent（引用模型 / Prompt / 知识库 ID），最后供应商与模型，
     * 保证各服务启动后读取到的引用关系一致。
     */
    @PostConstruct
    public void init() {
        // 租户：覆盖企业版 / 专业版 / 标准版，含“配额预警”租户用于演示告警与限流。
        tenants.add(of(
                "id", "T-1001", "name", "华东师范大学", "shortName", "华东师大", "plan", "企业版",
                "orgs", list("信息工程学院", "机电工程系", "护理学院", "教务处"),
                "students", 12800, "teachers", 860, "tokenQuota", 50_000_000L, "tokenUsed", 31_420_000L,
                "monthlyBudget", 120_000, "monthlyCost", 78_640, "status", "正常", "expireAt", "2027-08-31",
                "contact", "王老师 · 021-6223****", "createdAt", "2024-09-01"));
        tenants.add(of(
                "id", "T-1002", "name", "浙江机电职业技术学院", "shortName", "浙机电", "plan", "专业版",
                "orgs", list("智能制造学院", "自动化系", "实训中心"),
                "students", 8600, "teachers", 520, "tokenQuota", 30_000_000L, "tokenUsed", 18_760_000L,
                "monthlyBudget", 60_000, "monthlyCost", 42_180, "status", "正常", "expireAt", "2027-03-31",
                "contact", "李主任 · 0571-8777****", "createdAt", "2025-03-12"));
        tenants.add(of(
                "id", "T-1003", "name", "星火教育集团", "shortName", "星火教育", "plan", "标准版",
                "orgs", list("教研中心", "运营中心"),
                "students", 3200, "teachers", 210, "tokenQuota", 12_000_000L, "tokenUsed", 9_860_000L,
                "monthlyBudget", 30_000, "monthlyCost", 24_620, "status", "配额预警", "expireAt", "2026-12-31",
                "contact", "赵经理 · 020-3888****", "createdAt", "2025-11-08"));
        tenants.add(of(
                "id", "T-1004", "name", "苏州卫生职业技术学院", "shortName", "苏卫院", "plan", "专业版",
                "orgs", list("护理学院", "临床医学院", "实训中心"),
                "students", 6400, "teachers", 430, "tokenQuota", 25_000_000L, "tokenUsed", 14_320_000L,
                "monthlyBudget", 55_000, "monthlyCost", 36_540, "status", "正常", "expireAt", "2027-06-30",
                "contact", "孙老师 · 0512-6260****", "createdAt", "2025-06-18"));

        // 用户：演示密码统一为 123456，仅用于本地演示登录。
        users.add(of("id", "U-1001", "username", "student", "password", "123456", "name", "林晓", "role", "student",
                "roleName", "学生", "tenantId", "T-1001", "tenantName", "华东师范大学", "org", "机电工程系 · 机电 2301",
                "avatar", "LX", "email", "linxiao@ecnu.edu.cn", "phone", "138****6621", "status", "在线"));
        users.add(of("id", "U-1002", "username", "teacher", "password", "123456", "name", "陈立", "role", "teacher",
                "roleName", "教师", "tenantId", "T-1001", "tenantName", "华东师范大学", "org", "机电工程系 · 实训教研组",
                "avatar", "CL", "email", "chenli@ecnu.edu.cn", "phone", "139****2088", "status", "在线"));
        users.add(of("id", "U-1003", "username", "operator", "password", "123456", "name", "周敏", "role", "operator",
                "roleName", "平台运营", "tenantId", "T-1001", "tenantName", "华东师范大学", "org", "信息化办公室 · AI 平台组",
                "avatar", "ZM", "email", "zhoumin@ecnu.edu.cn", "phone", "137****5510", "status", "在线"));
        users.add(of("id", "U-1004", "username", "admin", "password", "123456", "name", "沈舟", "role", "admin",
                "roleName", "超级管理员", "tenantId", "T-1001", "tenantName", "华东师范大学", "org", "信息化办公室",
                "avatar", "SZ", "email", "shenzhou@ecnu.edu.cn", "phone", "136****9102", "status", "在线"));
        users.add(of("id", "U-1005", "username", "teacher2", "password", "123456", "name", "顾雯", "role", "teacher",
                "roleName", "教师", "tenantId", "T-1001", "tenantName", "华东师范大学", "org", "护理学院 · 基础护理教研室",
                "avatar", "GW", "email", "guwen@ecnu.edu.cn", "phone", "135****7742", "status", "离线"));

        // Agent：按教学场景划分，kbIds / toolIds 决定运行时的检索范围与可用工具。
        agents.add(of("id", "AG-01", "name", "教学助理", "code", "teaching-assistant", "scene", "教学答疑",
                "description", "基于教材与实验指导书回答课程问题，强制引用溯源，无依据时拒答并引导人工答疑。",
                "modelId", "qwen2.5-72b-instruct", "promptId", "P-01", "kbIds", list("KB-01", "KB-02", "KB-03"),
                "toolIds", list("knowledge.search", "student.get_profile", "knowledge.get_document"),
                "status", "已发布", "version", "v12", "owner", "周敏", "temperature", 0.3, "maxSteps", 6,
                "todaySessions", 4286, "satisfaction", 96.2, "citationCoverage", 93.5, "avgLatencyMs", 860,
                "tags", list("RAG", "引用溯源", "多轮对话"), "updatedAt", "2026-11-27 16:20"));
        agents.add(of("id", "AG-02", "name", "仿真实训教练", "code", "simulation-coach", "scene", "仿真实训",
                "description", "读取虚拟仿真设备状态与故障码，给出下一步操作指引，写操作经教师确认后执行。",
                "modelId", "deepseek-v3", "promptId", "P-02", "kbIds", list("KB-02", "KB-04"),
                "toolIds", list("simulation.get_device_state", "simulation.get_fault_code", "simulation.reset_device", "knowledge.search"),
                "status", "已发布", "version", "v8", "owner", "陈立", "temperature", 0.2, "maxSteps", 8,
                "todaySessions", 3104, "satisfaction", 94.8, "citationCoverage", 88.6, "avgLatencyMs", 1120,
                "tags", list("MCP", "仿真设备", "HITL"), "updatedAt", "2026-11-26 10:12"));
        agents.add(of("id", "AG-03", "name", "出题评分官", "code", "exam-officer", "scene", "出题评分",
                "description", "依据教学大纲与 Rubric 批量生成试题，对主观题分项评分并给出可追溯的评语。",
                "modelId", "qwen2.5-72b-instruct", "promptId", "P-03", "kbIds", list("KB-01"),
                "toolIds", list("exam.generate_items", "exam.grade_answer"),
                "status", "已发布", "version", "v6", "owner", "周敏", "temperature", 0.4, "maxSteps", 4,
                "todaySessions", 1862, "satisfaction", 92.1, "citationCoverage", 76.4, "avgLatencyMs", 1640,
                "tags", list("微调", "Rubric", "批量"), "updatedAt", "2026-11-25 09:40"));
        agents.add(of("id", "AG-04", "name", "教务数据助手", "code", "academic-assistant", "scene", "教务管理",
                "description", "自然语言查询考勤、成绩与课时数据，返回结构化表格与图表，数据权限按组织过滤。",
                "modelId", "gpt-4.1-mini", "promptId", "P-05", "kbIds", list("KB-05"),
                "toolIds", list("academic.query_attendance", "academic.query_grade"),
                "status", "已发布", "version", "v4", "owner", "沈舟", "temperature", 0.1, "maxSteps", 5,
                "todaySessions", 842, "satisfaction", 98.0, "citationCoverage", 71.2, "avgLatencyMs", 640,
                "tags", list("工具调用", "数据权限"), "updatedAt", "2026-11-24 14:05"));
        agents.add(of("id", "AG-05", "name", "实验安全官", "code", "safety-officer", "scene", "安全合规",
                "description", "危化品与实验室安全问答，命中高风险操作时强制引用规范条款并推送至安全员。",
                "modelId", "qwen2.5-32b-instruct", "promptId", "P-04", "kbIds", list("KB-04", "KB-05"),
                "toolIds", list("knowledge.search", "ops.create_ticket"),
                "status", "已发布", "version", "v3", "owner", "周敏", "temperature", 0.1, "maxSteps", 4,
                "todaySessions", 621, "satisfaction", 97.5, "citationCoverage", 96.8, "avgLatencyMs", 520,
                "tags", list("安全", "拒答策略"), "updatedAt", "2026-11-23 11:35"));
        agents.add(of("id", "AG-06", "name", "护理实训助教", "code", "nursing-assistant", "scene", "护理实训",
                "description", "静脉输液、无菌操作等护理实训的步骤讲解与评分要点提示，术语遵循护理学院词表。",
                "modelId", "qwen2.5-32b-instruct", "promptId", "P-01", "kbIds", list("KB-03"),
                "toolIds", list("knowledge.search", "knowledge.get_document"),
                "status", "灰度中", "version", "v2", "owner", "顾雯", "temperature", 0.3, "maxSteps", 5,
                "todaySessions", 478, "satisfaction", 95.1, "citationCoverage", 94.2, "avgLatencyMs", 790,
                "tags", list("护理", "评分量表"), "updatedAt", "2026-11-28 08:50"));

        // 供应商：weight 表示流量权重（合计 100），status 异常时模型网关据此熔断降级。
        providers.add(of("id", "PV-01", "name", "私有化推理集群", "type", "vLLM", "endpoint", "https://llm.edu.internal/v1",
                "region", "校内机房", "status", "健康", "latencyP95", 620, "errorRate", 0.12, "qps", 326,
                "models", list("qwen2.5-72b-instruct", "qwen2.5-32b-instruct"), "weight", 55));
        providers.add(of("id", "PV-02", "name", "DeepSeek 公有云", "type", "OpenAI 兼容", "endpoint", "https://api.deepseek.com/v1",
                "region", "华东", "status", "健康", "latencyP95", 880, "errorRate", 0.31, "qps", 184,
                "models", list("deepseek-v3"), "weight", 25));
        providers.add(of("id", "PV-03", "name", "Azure OpenAI", "type", "Azure", "endpoint", "https://eduagent.openai.azure.com",
                "region", "East Asia", "status", "降级", "latencyP95", 1460, "errorRate", 2.8, "qps", 62,
                "models", list("gpt-4.1-mini"), "weight", 12));
        providers.add(of("id", "PV-04", "name", "向量与重排服务", "type", "Toolchain", "endpoint", "https://toolchain.edu.internal",
                "region", "校内机房", "status", "健康", "latencyP95", 86, "errorRate", 0.02, "qps", 412,
                "models", list("bge-m3", "bge-reranker-v2-m3"), "weight", 8));

        // 模型：inputPrice / outputPrice 单位为“元 / 千 Token”，type 区分 chat / embedding / rerank。
        models.add(of("id", "qwen2.5-72b-instruct", "name", "Qwen2.5-72B-Instruct", "vendor", "阿里通义",
                "type", "chat", "deployment", "私有化", "contextWindow", 131072, "inputPrice", 0.004,
                "outputPrice", 0.012, "enabled", true, "weight", 45, "latencyP95", 620,
                "qps", 326, "errorRate", 0.12, "todayCalls", 8642, "todayTokens", 18_420_000L,
                "status", "健康", "providerId", "PV-01", "note", "教学答疑与出题主模型"));
        models.add(of("id", "deepseek-v3", "name", "DeepSeek-V3", "vendor", "深度求索",
                "type", "chat", "deployment", "公有云", "contextWindow", 65536, "inputPrice", 0.002,
                "outputPrice", 0.008, "enabled", true, "weight", 30, "latencyP95", 880,
                "qps", 184, "errorRate", 0.31, "todayCalls", 6120, "todayTokens", 12_860_000L,
                "status", "健康", "providerId", "PV-02", "note", "仿真实训与长上下文场景"));
        models.add(of("id", "gpt-4.1-mini", "name", "GPT-4.1-mini", "vendor", "OpenAI",
                "type", "chat", "deployment", "公有云", "contextWindow", 128000, "inputPrice", 0.003,
                "outputPrice", 0.011, "enabled", true, "weight", 15, "latencyP95", 1460,
                "qps", 62, "errorRate", 2.8, "todayCalls", 2180, "todayTokens", 4_320_000L,
                "status", "降级", "providerId", "PV-03", "note", "已触发熔断，权重降至 5%"));
        models.add(of("id", "qwen2.5-32b-instruct", "name", "Qwen2.5-32B-Instruct", "vendor", "阿里通义",
                "type", "chat", "deployment", "私有化", "contextWindow", 32768, "inputPrice", 0.0015,
                "outputPrice", 0.005, "enabled", true, "weight", 10, "latencyP95", 480,
                "qps", 146, "errorRate", 0.08, "todayCalls", 3420, "todayTokens", 5_640_000L,
                "status", "健康", "providerId", "PV-01", "note", "安全问答与护理场景轻量模型"));
        models.add(of("id", "bge-m3", "name", "BGE-M3", "vendor", "BAAI", "type", "embedding",
                "deployment", "私有化", "contextWindow", 8192, "inputPrice", 0.0002, "outputPrice", 0,
                "enabled", true, "weight", 0, "latencyP95", 42, "qps", 512, "errorRate", 0.01,
                "todayCalls", 28_420, "todayTokens", 46_200_000L, "status", "健康", "providerId", "PV-04",
                "note", "1024 维多语言向量，稠密 + 稀疏"));
        models.add(of("id", "bge-reranker-v2-m3", "name", "BGE-Reranker-v2-M3", "vendor", "BAAI", "type", "rerank",
                "deployment", "私有化", "contextWindow", 8192, "inputPrice", 0.0001, "outputPrice", 0,
                "enabled", true, "weight", 0, "latencyP95", 96, "qps", 386, "errorRate", 0.02,
                "todayCalls", 16_840, "todayTokens", 0L, "status", "健康", "providerId", "PV-04",
                "note", "top-20 重排至 top-5"));
    }

    /**
     * 按租户 ID 查找租户。
     *
     * @param id 租户 ID，如 {@code T-1001}
     * @return 命中时返回租户 Map，否则返回空 Optional
     */
    public Optional<Map<String, Object>> tenant(String id) {
        return tenants.stream().filter(t -> id.equals(t.get("id"))).findFirst();
    }

    /**
     * 按用户 ID 查找用户。
     *
     * @param id 用户 ID，如 {@code U-1001}
     * @return 命中时返回用户 Map，否则返回空 Optional
     */
    public Optional<Map<String, Object>> user(String id) {
        return users.stream().filter(u -> id.equals(u.get("id"))).findFirst();
    }

    /**
     * 按登录名查找用户，供认证流程使用。
     *
     * @param username 登录名，如 {@code student}
     * @return 命中时返回用户 Map，否则返回空 Optional
     */
    public Optional<Map<String, Object>> userByUsername(String username) {
        return users.stream().filter(u -> username.equals(u.get("username"))).findFirst();
    }

    /**
     * 按 Agent ID 查找 Agent Profile。
     *
     * @param id Agent ID，如 {@code AG-01}
     * @return 命中时返回 Agent 配置 Map，否则返回空 Optional
     */
    public Optional<Map<String, Object>> agent(String id) {
        return agents.stream().filter(a -> id.equals(a.get("id"))).findFirst();
    }

    /**
     * 按模型 ID 查找模型元信息（价格、健康状态、权重等）。
     *
     * @param id 模型 ID，如 {@code qwen2.5-72b-instruct}
     * @return 命中时返回模型 Map，否则返回空 Optional
     */
    public Optional<Map<String, Object>> model(String id) {
        return models.stream().filter(m -> id.equals(m.get("id"))).findFirst();
    }

    /**
     * 按 ID 获取 Agent，找不到时直接抛出异常，供上层“必须存在”的场景使用。
     *
     * @param id Agent ID
     * @return Agent 配置 Map
     * @throws IllegalArgumentException Agent 不存在时抛出
     */
    public Map<String, Object> agentOrThrow(String id) {
        return agent(id).orElseThrow(() -> new IllegalArgumentException("Agent 不存在: " + id));
    }
}
