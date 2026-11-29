package com.eduagent.kernel.rag;

import com.eduagent.common.Ids;
import com.eduagent.spi.core.Retriever;
import com.eduagent.spi.model.RetrievalQuery;
import com.eduagent.spi.model.RetrievedChunk;
import com.eduagent.spi.port.AuditPort;
import com.eduagent.spi.model.AuditRecord;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.eduagent.common.Maps.list;
import static com.eduagent.common.Maps.of;

/**
 * 知识库与 RAG 检索：结构感知切分、向量召回、BM25 召回、RRF 融合与重排。
 * 演示环境使用确定性哈希向量与内存倒排；生产环境由 Python 工具链产生 BGE-M3 向量并落 pgvector/ES。
 * <p>
 * 在平台中的位置：Agent 运行时的检索后端，实现 SPI 的 {@link Retriever}。
 * ChatService 在计划需要检索时调用 {@link #retrieve}；工具网关的 knowledge.* 工具复用本服务；
 * 控制台通过 {@link #bases} / {@link #documents} / {@link #search} 管理与验证知识库。
 * 依赖：{@link AuditPort} 记录检索、上传、重建与删除等操作。
 * 关键规则：检索分数 = RRF 融合分 + 向量分 + BM25 分 + 词覆盖 + 标题命中加权；
 * 未开启 rerank 时使用精简权重；检索结果始终标注页码与引用片段。
 */
@Service
public class KnowledgeService implements Retriever {

    /** 时间戳格式（精确到分钟）。 */
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** 英文 / 数字 / 下划线 / 点 / 连字符的词元匹配，长度 &gt; 1 才计入。 */
    private static final Pattern ASCII_WORD = Pattern.compile("[a-zA-Z0-9_.-]+");
    /** 连续中文片段，用于切成二元组。 */
    private static final Pattern CJK_RUN = Pattern.compile("[\\u4e00-\\u9fa5]+");

    /** 中文停用词表：单字与常见疑问/口语短语，避免拉低 BM25 区分度。 */
    private static final Set<String> STOP = Set.of(
            "的", "了", "是", "在", "和", "与", "及", "或", "怎么", "如何", "什么", "为什么", "请问", "一下",
            "这个", "那个", "可以", "需要", "应该", "问题", "我们", "你们", "老师", "同学", "帮我", "我想",
            "如果", "以及", "进行", "出现", "发生", "时候", "是否", "有没有", "怎么办");

    /**
     * 知识片段（chunk）：检索与引用的最小单位。
     *
     * @param id      片段 ID，形如 {@code CK-D-1001-1}
     * @param docId   所属文档 ID
     * @param docName 所属文档名
     * @param kbId    所属知识库 ID
     * @param kbName  所属知识库名
     * @param page    页码（用于引用定位）
     * @param title   片段标题（章节标题）
     * @param content 片段正文
     */
    public record Chunk(String id, String docId, String docName, String kbId, String kbName,
                        int page, String title, String content) {
    }

    private final AuditPort auditPort;

    /** 知识库列表：含切片参数（chunkSize / overlap）与命中率等运营指标。 */
    private final List<Map<String, Object>> bases = new ArrayList<>();
    /** 文档列表：元信息 + 预览地址 + 过期时间。 */
    private final List<Map<String, Object>> documents = new ArrayList<>();
    /** 全量片段：检索时按知识库范围过滤后参与打分。 */
    private final List<Chunk> chunks = new ArrayList<>();

    /**
     * 构造知识服务。
     *
     * @param auditPort 审计端口
     */
    public KnowledgeService(AuditPort auditPort) {
        this.auditPort = auditPort;
    }

    /**
     * 启动时装载演示知识库与文档片段。
     */
    @PostConstruct
    public void init() {
        seedBases();
        seedDocuments();
    }

    // ---------------------------------------------------------------- seed

    /**
     * 装载知识库元数据：5 个库，覆盖理论教学、仿真实训、护理、安全与教务场景。
     * chunkSize=512、overlap=64 为统一切片参数。
     */
    private void seedBases() {
        bases.add(of("id", "KB-01", "name", "机电实训教材库", "scene", "理论教学",
                "description", "覆盖伺服系统、数控机床、PLC 与机电一体化课程的教材、实验指导书与图册。",
                "docCount", 286, "chunkCount", 18420, "size", "3.8 GB", "coverage", 87.4,
                "embedding", "BGE-M3 · 1024d", "rerank", "bge-reranker-v2-m3", "status", "已就绪",
                "updatedAt", "2026-11-28 09:12", "owner", "教研中心 · 王珂", "permission", "本租户教师与学生",
                "chunkSize", 512, "overlap", 64, "vectorCount", 18420, "hitRate30d", 78.6));
        bases.add(of("id", "KB-02", "name", "虚拟仿真操作手册", "scene", "仿真实训",
                "description", "仿真平台学生端操作、设备手册、故障码表与标准作业流程。",
                "docCount", 142, "chunkCount", 9860, "size", "2.1 GB", "coverage", 82.1,
                "embedding", "BGE-M3 · 1024d", "rerank", "bge-reranker-v2-m3", "status", "已就绪",
                "updatedAt", "2026-11-27 18:40", "owner", "实训中心 · 陈立", "permission", "本租户教师与学生",
                "chunkSize", 512, "overlap", 64, "vectorCount", 9860, "hitRate30d", 74.2));
        bases.add(of("id", "KB-03", "name", "护理实训规范库", "scene", "护理实训",
                "description", "静脉输液、无菌操作、生命体征测量等护理实训评分量表与操作规范。",
                "docCount", 98, "chunkCount", 6240, "size", "1.4 GB", "coverage", 91.2,
                "embedding", "BGE-M3 · 1024d", "rerank", "bge-reranker-v2-m3", "status", "已就绪",
                "updatedAt", "2026-11-26 15:22", "owner", "护理学院 · 顾雯", "permission", "护理学院教师与学生",
                "chunkSize", 512, "overlap", 64, "vectorCount", 6240, "hitRate30d", 81.5));
        bases.add(of("id", "KB-04", "name", "危化品与实验室安全", "scene", "安全合规",
                "description", "危化品分类储存、应急处置、实验室准入与安全检查制度。",
                "docCount", 64, "chunkCount", 3780, "size", "860 MB", "coverage", 94.6,
                "embedding", "BGE-M3 · 1024d", "rerank", "bge-reranker-v2-m3", "status", "已就绪",
                "updatedAt", "2026-11-25 11:08", "owner", "安全办 · 周敏", "permission", "全租户只读",
                "chunkSize", 512, "overlap", 64, "vectorCount", 3780, "hitRate30d", 86.3));
        bases.add(of("id", "KB-05", "name", "教务制度与流程", "scene", "教务管理",
                "description", "实训课考勤、补训、成绩评定、设备借用等教务制度与常见问答。",
                "docCount", 52, "chunkCount", 2140, "size", "320 MB", "coverage", 78.8,
                "embedding", "BGE-M3 · 1024d", "rerank", "bge-reranker-v2-m3", "status", "索引中",
                "updatedAt", "2026-11-28 08:30", "owner", "教务处 · 沈舟", "permission", "本租户教师与教务",
                "chunkSize", 512, "overlap", 64, "vectorCount", 1920, "hitRate30d", 69.4));
    }

    /**
     * 装载演示文档与片段：每篇文档通过 {@link #addDoc} 传入若干“标题、页码、正文”三元组。
     */
    private void seedDocuments() {
        // D-1001：伺服电机故障排查，含 3 个片段（故障树、标准步骤、AL.32 处理）
        addDoc("D-1001", "KB-01", "伺服电机复位故障排查手册", "PDF", "12.4 MB", 42, 86,
                "已就绪", "2026-11-27 16:20", "王珂", "v3", 96.4, list("故障排查", "伺服", "引用密集"),
                "第 5 章 复位失败故障树", 12,
                "伺服电机复位失败的常见原因分为四类：急停回路未闭合、驱动器报警未清除、编码器信号异常、机械限位未释放。" +
                        "排查时应先确认急停按钮与安全门回路处于闭合状态，再读取驱动器面板报警代码。" +
                        "若显示 AL.32，表示过载保护动作，需检查负载是否卡滞，并等待驱动器散热 5 分钟后再复位。" +
                        "编码器电缆屏蔽层必须单端接地，屏蔽层破损会导致位置反馈跳变，表现为复位过程中反复报警。",
                "第 5 章 复位标准操作步骤", 18,
                "复位标准操作步骤：第一步，确认设备总电源与 24V 控制电源正常；第二步，检查急停按钮是否旋起、安全门磁开关是否闭合；" +
                        "第三步，记录驱动器报警代码并对照手册第 6 章故障码表；第四步，清除报警后执行回零，回零速度不高于 200 mm/min；" +
                        "第五步，回零完成后点动验证限位与原点信号。若连续三次复位失败，应停止操作并联系实训教师，禁止短接安全回路。",
                "第 6 章 AL.32 过载保护处理", 26,
                "AL.32 为驱动器过载保护。处理顺序：断开使能，检查电机与丝杠是否卡滞；测量三相电流是否平衡；" +
                        "检查负载率参数与电子齿轮比设置；确认散热风扇运转正常。排除机械卡滞并等待 5 分钟后，长按 RESET 键 3 秒清除报警。" +
                        "若 30 分钟内再次出现 AL.32，需记录故障日志并更换驱动器做交叉验证。");

        addDoc("D-1002", "KB-01", "DCS 温控回路实验指导书", "PDF", "8.6 MB", 36, 72,
                "已就绪", "2026-11-26 10:05", "陈立", "v5", 92.8, list("DCS", "PID", "实验指导"),
                "实验三 PID 参数整定", 18,
                "温控回路采用 PID 控制，整定顺序为先比例、再积分、最后微分。先将积分时间置最大、微分置零，" +
                        "比例带由 20% 逐步减小至系统出现 1/4 衰减振荡，此时记录临界比例度；积分时间取临界周期的 0.5 倍，" +
                        "微分时间取积分时间的 0.125 倍。整定过程中每次修改参数后应等待 2 个完整振荡周期再观察曲线。" +
                        "若温度超调超过设定值的 15%，应适当增大比例带并减小积分作用。",
                "实验三 数据记录要求", 24,
                "每组需记录设定值、初始温度、稳态误差、超调量、调节时间与衰减比，并导出趋势曲线截图。" +
                        "数据记录表必须包含采样时间戳，采样周期为 5 秒。实验结束后将曲线与参数写入实验报告，教师按评分量表逐项打分。");

        addDoc("D-1003", "KB-01", "数控机床对刀标准作业流程 SOP", "DOCX", "5.2 MB", 24, 48,
                "已就绪", "2026-11-25 14:32", "王珂", "v2", 89.5, list("数控", "对刀", "SOP"),
                "对刀标准作业流程", 6,
                "对刀流程：回参考点，确认机床坐标系；装夹工件并清洁定位面；选择基准刀并安装到主轴；" +
                        "以 800 r/min 试切端面，记录 Z 向坐标；试切外圆，记录 X 向坐标；将测量值输入刀补表并调用 G43 验证。" +
                        "对刀完成后必须进行空运行验证，确认刀具轨迹与工件余量无干涉。",
                "刀补输入与验证", 11,
                "刀补表输入时注意刀尖半径补偿方向 G41/G42 与走刀方向一致。首件加工前执行单段运行，进给倍率降至 25%。" +
                        "若出现尺寸偏差，优先复查对刀点与刀补号是否对应，再检查工件坐标系是否被误改。");

        addDoc("D-1004", "KB-01", "PLC 梯形图编程规范", "PDF", "9.1 MB", 58, 116,
                "已就绪", "2026-11-24 09:18", "王珂", "v4", 90.2, list("PLC", "编程规范"),
                "常见编程错误", 33,
                "梯形图常见错误包括双线圈输出、上升沿指令使用不当、定时器重复使用与扫描周期估算错误。" +
                        "同一输出线圈在一个程序块中只能出现一次；上升沿应使用边沿存储位，避免每个扫描周期都触发。" +
                        "定时器编号不得在多个子程序中复用；复杂逻辑应拆分为功能块并添加注释。",
                "程序调试与在线监控", 41,
                "调试时先进行离线语法检查，再下载到仿真 PLC 验证。在线监控应观察关键变量与扫描周期，修改程序前备份原工程。" +
                        "下载程序必须处于设备停止状态，并在实训教师确认后执行。");

        addDoc("D-1005", "KB-01", "机电一体化实训安全须知", "DOCX", "2.4 MB", 12, 24,
                "已就绪", "2026-11-20 10:00", "陈立", "v1", 97.1, list("安全须知"),
                "实训前安全检查", 3,
                "进入实训室必须穿着工作服与绝缘鞋，长发束起，禁止佩戴手表与戒指。开机前检查急停按钮、安全门与接地线。" +
                        "设备运行中禁止将手伸入运动部件区域，异常声响或异味应立即按下急停并报告教师。",
                "设备异常处置", 9,
                "设备出现冒烟、异响、漏电时，第一时间按下急停并切断总电源，疏散周边人员，禁止自行拆卸。" +
                        "由实训教师填写设备故障单并联系维修人员，故障未排除前不得重新上电。");

        addDoc("D-2001", "KB-02", "工业机器人安全操作规程", "PDF", "6.8 MB", 32, 64,
                "已就绪", "2026-11-27 18:40", "陈立", "v2", 93.6, list("机器人", "安全"),
                "运行前检查", 8,
                "工业机器人运行前检查：确认示教器急停有效、安全围栏门锁正常、工作区域无人、程序与工件匹配。" +
                        "手动模式下速度倍率不得超过 10%，进入工作区域必须按下示教器使能键并保持三点支撑。",
                "异常与碰撞处理", 21,
                "发生碰撞后立即松开使能键并按下急停，记录报警代码与碰撞位置，检查末端执行器与工件是否损坏。" +
                        "恢复前需低速点动验证各轴运动范围，确认无误后方可自动运行。");

        addDoc("D-2002", "KB-02", "虚拟仿真平台学生端操作手册", "PDF", "4.2 MB", 28, 56,
                "已就绪", "2026-11-26 16:12", "陈立", "v3", 95.2, list("仿真平台", "学生端"),
                "进入实验与设备连接", 5,
                "登录仿真平台后进入我的课程，选择实验项目并点击开始实验。首次进入需完成安全测评，得分 80 分以上方可操作设备。" +
                        "设备连接成功后，右侧状态栏显示电压、转速、温度与故障码，数据刷新周期为 1 秒。",
                "实验保存与提交", 19,
                "实验过程中系统每 30 秒自动保存快照，学生也可手动保存。完成实验后点击提交，系统生成实验报告草稿，" +
                        "教师批阅后可在成绩中心查看得分与评语。");

        addDoc("D-3001", "KB-03", "静脉输液操作评分量表", "DOCX", "3.6 MB", 18, 36,
                "已就绪", "2026-11-26 15:22", "顾雯", "v4", 94.8, list("护理", "评分量表"),
                "评分项目与分值", 4,
                "静脉输液操作评分共 100 分：核对与解释 10 分，用物准备 10 分，穿刺前消毒 15 分，静脉穿刺 25 分，" +
                        "固定与调速 15 分，健康教育 10 分，操作后处理 10 分，人文关怀 5 分。" +
                        "任一无菌原则错误直接扣 20 分并记录为关键缺陷。",
                "常见扣分点", 9,
                "常见扣分点：未双人核对、消毒范围不足 8 cm、穿刺角度过大、未一次排气成功、调速未观察滴速、" +
                        "未告知患者注意事项。评分时需同时记录操作时间，超过 12 分钟按超时扣 5 分。");

        addDoc("D-3002", "KB-03", "无菌操作实训规范", "PDF", "5.4 MB", 26, 52,
                "已就绪", "2026-11-25 09:44", "顾雯", "v2", 92.4, list("无菌操作", "护理"),
                "无菌操作原则", 6,
                "无菌操作原则：无菌物品与非无菌物品分开放置；无菌包外注明名称与灭菌日期；打开无菌包后有效期为 24 小时；" +
                        "取用无菌物品须使用无菌持物钳；手臂不可跨越无菌区；怀疑物品污染即视为污染。",
                "无菌手套穿戴", 13,
                "戴无菌手套前先洗手并擦干，打开手套包，一手捏住手套翻折处戴入，另一手插入手套翻折内面戴入。" +
                        "戴好后将翻折处翻转套住袖口，检查有无破损，并用无菌生理盐水冲洗滑石粉。");

        addDoc("D-4001", "KB-04", "危化品储存与应急处置规范", "PDF", "7.2 MB", 64, 128,
                "已就绪", "2026-11-25 11:08", "周敏", "v3", 96.1, list("危化品", "应急"),
                "分类储存要求", 12,
                "危化品必须按氧化性、易燃性、腐蚀性、毒性分类分区储存，禁忌物料不得混放。储存柜应通风良好，" +
                        "温度不高于 30℃，并配备防泄漏托盘与洗眼器。每季度盘点一次，账物相符率达到 100%。",
                "泄漏应急处置", 28,
                "发生泄漏时立即疏散无关人员，佩戴防毒面具与耐酸碱手套，关闭泄漏源并用吸附棉围堵。" +
                        "少量泄漏可用沙土吸附后收集到专用容器，大量泄漏立即上报安全办并启动应急预案，禁止用水直接冲洗。");

        addDoc("D-5001", "KB-05", "实训课考勤与补训管理办法", "DOCX", "1.8 MB", 10, 20,
                "已就绪", "2026-11-28 08:30", "沈舟", "v2", 88.6, list("考勤", "补训"),
                "考勤规则", 3,
                "实训课考勤采用人脸识别与教师点名双重确认。迟到 10 分钟以内记迟到，超过 10 分钟记缺勤。" +
                        "缺勤学时达到课程总学时 1/3 的学生不得参加期末考核，需完成补训后方可获得考核资格。",
                "补训申请流程", 6,
                "学生因病因事缺勤，应在 3 个工作日内通过教务系统提交补训申请，附请假条或医院证明。" +
                        "教师审批后安排补训时段，补训完成后由教师录入补训成绩，系统自动恢复考核资格。");

        addDoc("D-5002", "KB-05", "实训成绩评定实施细则", "PDF", "2.2 MB", 14, 28,
                "已就绪", "2026-11-24 13:10", "沈舟", "v1", 90.4, list("成绩", "评定"),
                "成绩构成", 5,
                "实训成绩由过程性考核 40%、操作考核 40%、实训报告 20% 构成。过程性考核包括考勤、课堂表现与阶段任务；" +
                        "操作考核按评分量表现场打分；实训报告按完整性、规范性与反思深度评分。",
                "缓考与重修", 11,
                "因故不能参加操作考核的学生可申请缓考，需在考核前 3 个工作日提交申请。成绩不合格者可参加一次补考，" +
                        "补考仍不合格需重修课程，重修成绩最高记 60 分。");
    }

    /**
     * 新增一篇文档，并按每 3 个参数（标题、页码、正文）切出一组片段。
     *
     * @param docId      文档 ID
     * @param kbId       所属知识库 ID
     * @param name       文档名
     * @param type       文件类型（PDF / DOCX 等）
     * @param size       文件大小展示值
     * @param pages      页数
     * @param chunkCount 片段数
     * @param status     索引状态
     * @param updatedAt  更新时间
     * @param owner      负责人
     * @param version    文档版本
     * @param coverage   解析覆盖率（%）
     * @param tags       标签
     * @param sections   可变参数，按“标题、页码、正文”三元组重复
     */
    private void addDoc(String docId, String kbId, String name, String type, String size, int pages, int chunkCount,
                        String status, String updatedAt, String owner, String version, double coverage,
                        List<String> tags, Object... sections) {
        Map<String, Object> kb = base(kbId).orElseThrow();
        // 文档元信息：预览 URL 指向 MinIO，15 分钟后过期，模拟带时效的受控访问
        Map<String, Object> doc = of(
                "id", docId, "kbId", kbId, "kbName", kb.get("name"), "name", name, "type", type,
                "size", size, "pages", pages, "chunkCount", chunkCount, "status", status,
                "updatedAt", updatedAt, "owner", owner, "version", version, "coverage", coverage,
                "tags", tags, "parseEngine", "PyMuPDF + 版面还原",
                "checksum", "sha256:" + Integer.toHexString((docId + name).hashCode()) + "e8c1",
                "previewUrl", "minio://edu-agent/kb/" + docId + "/" + name + "." + type.toLowerCase(),
                "expireAt", LocalDateTime.now().plusMinutes(15).format(TS));
        documents.add(doc);
        // 每 3 个参数构成一个片段：标题、页码、正文
        for (int i = 0; i + 2 < sections.length; i += 3) {
            String title = String.valueOf(sections[i]);
            int page = (int) sections[i + 1];
            String content = String.valueOf(sections[i + 2]);
            chunks.add(new Chunk("CK-" + docId + "-" + (i / 3 + 1), docId, name, kbId,
                    String.valueOf(kb.get("name")), page, title, content));
        }
    }

    // ---------------------------------------------------------------- query

    /**
     * 列出知识库。
     *
     * @return 知识库列表
     */
    public List<Map<String, Object>> bases() {
        return bases;
    }

    /**
     * 按知识库与关键词筛选文档。
     *
     * @param kbId    知识库 ID，空表示全部
     * @param keyword 关键词，匹配名称或标签，空表示不过滤
     * @return 按更新时间倒序的文档列表
     */
    public List<Map<String, Object>> documents(String kbId, String keyword) {
        return documents.stream()
                .filter(d -> kbId == null || kbId.isBlank() || kbId.equals(d.get("kbId")))
                .filter(d -> keyword == null || keyword.isBlank()
                        || String.valueOf(d.get("name")).contains(keyword)
                        || String.valueOf(d.get("tags")).contains(keyword))
                .sorted(Comparator.comparing((Map<String, Object> d) -> String.valueOf(d.get("updatedAt"))).reversed())
                .toList();
    }

    /**
     * 文档详情：元信息 + 片段列表 + 受控访问配置。
     *
     * @param docId 文档 ID
     * @return 文档详情
     * @throws IllegalArgumentException 文档不存在时抛出
     */
    public Map<String, Object> document(String docId) {
        Map<String, Object> doc = documents.stream().filter(d -> docId.equals(d.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("文档不存在: " + docId));
        List<Map<String, Object>> docChunks = chunks.stream().filter(c -> docId.equals(c.docId()))
                .map(c -> of("id", c.id(), "page", c.page(), "title", c.title(), "content", c.content(),
                        "tokens", tokenize(c.content()).size()))
                .toList();
        Map<String, Object> result = new LinkedHashMap<>(doc);
        result.put("chunkDetails", docChunks);
        result.put("access", of("url", doc.get("previewUrl"), "expireAt", doc.get("expireAt"),
                "watermark", "华东师范大学 · 内部资料", "downloadAllowed", false, "printAllowed", true));
        return result;
    }

    /**
     * 文档预览（带水印、禁止下载）。
     *
     * @param docId 文档 ID
     * @return 预览信息
     * @throws IllegalArgumentException 文档不存在时抛出
     */
    public Map<String, Object> preview(String docId) {
        Map<String, Object> doc = document(docId);
        return of("docId", docId, "name", doc.get("name"), "type", doc.get("type"),
                "size", doc.get("size"), "pages", doc.get("pages"), "url", doc.get("previewUrl"),
                "expireAt", doc.get("expireAt"), "watermark", "华东师范大学 · 内部资料",
                "chunks", doc.get("chunkDetails"), "downloadAllowed", false);
    }

    /**
     * 控制台检索入口：执行检索、记录审计，并补充改写文本、耗时与策略说明。
     *
     * @param tenantId 租户 ID
     * @param query    原始查询
     * @param kbIds    限定知识库 ID 列表，null/空表示全部
     * @param topK     返回条数
     * @param hybrid   是否启用 BM25 混合召回
     * @param rerank   是否启用重排加权
     * @param actor    操作人（审计用）
     * @param ip       来源 IP（审计用）
     * @return 检索结果视图，含策略、候选数与片段列表
     */
    public Map<String, Object> search(String tenantId, String query, List<String> kbIds, int topK,
                                      boolean hybrid, boolean rerank, String actor, String ip) {
        long start = System.nanoTime();
        List<RetrievedChunk> hits = retrieve(new RetrievalQuery(tenantId, kbIds, query, topK, hybrid, rerank));
        // 纳秒转毫秒，用于展示检索延迟
        long latency = (System.nanoTime() - start) / 1_000_000;
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "KB_RETRIEVE",
                "knowledge", String.join(",", kbIds == null ? List.of("全部") : kbIds),
                "检索：" + query + "，命中 " + hits.size() + " 条", ip, "成功",
                LocalDateTime.now().format(TS)));
        List<Map<String, Object>> list = hits.stream().map(h -> of(
                "chunkId", h.chunkId(), "docId", h.docId(), "docName", h.docName(),
                "kbId", h.kbId(), "kbName", h.kbName(), "page", h.page(), "title", h.title(),
                "content", h.content(), "score", round(h.score()),
                "vectorScore", round(h.vectorScore()), "bm25Score", round(h.bm25Score()))).toList();
        return of("query", query, "rewritten", rewrite(query), "latencyMs", latency,
                "strategy", hybrid ? (rerank ? "向量 + BM25 → RRF(k=60) → Rerank" : "向量 + BM25 → RRF(k=60)")
                        : "向量召回",
                "vectorCandidates", Math.min(20, chunks.size()), "bm25Candidates", Math.min(20, chunks.size()),
                "returned", list.size(), "chunks", list);
    }

    /**
     * 核心检索实现：向量召回 + BM25 召回 → RRF 融合 → 重排加权 → 截断 topK。
     *
     * @param query 检索请求（租户、知识库范围、查询文本、topK、hybrid、rerank）
     * @return 按最终得分降序的检索片段；查询为空或无匹配范围时返回空列表
     */
    @Override
    public List<RetrievedChunk> retrieve(RetrievalQuery query) {
        String q = query.query() == null ? "" : query.query();
        // 空查询直接返回，避免无意义计算
        if (q.isBlank()) {
            return List.of();
        }
        String rewritten = rewrite(q);
        // 范围过滤：只保留请求指定知识库内的片段
        List<Chunk> scope = chunks.stream()
                .filter(c -> query.kbIds() == null || query.kbIds().isEmpty() || query.kbIds().contains(c.kbId()))
                .toList();
        if (scope.isEmpty()) {
            return List.of();
        }
        Set<String> qTokens = tokenize(rewritten);
        float[] qVec = embed(rewritten);

        // 向量召回：对每个片段（文档名 + 标题 + 正文）做确定性哈希嵌入后计算余弦相似度
        Map<String, Double> vector = new HashMap<>();
        for (Chunk c : scope) {
            vector.put(c.id(), cosine(qVec, embed(c.docName() + " " + c.title() + " " + c.content())));
        }
        Map<String, Double> bm25 = bm25(scope, qTokens);
        // 两路分数分别归一化到 0~1，便于后续线性加权
        normalize(vector);
        normalize(bm25);

        // 按向量分、BM25 分分别排序，得到两路排名
        List<Chunk> vectorRanked = new ArrayList<>(scope);
        vectorRanked.sort((a, b) -> Double.compare(vector.getOrDefault(b.id(), 0.0), vector.getOrDefault(a.id(), 0.0)));
        List<Chunk> bm25Ranked = new ArrayList<>(scope);
        bm25Ranked.sort((a, b) -> Double.compare(bm25.getOrDefault(b.id(), 0.0), bm25.getOrDefault(a.id(), 0.0)));

        // RRF 融合：k=60，分数累加 1/(k+rank)，多路召回排名越靠前贡献越大
        Map<String, Double> rrf = new HashMap<>();
        for (int i = 0; i < vectorRanked.size(); i++) {
            rrf.merge(vectorRanked.get(i).id(), 1.0 / (60 + i + 1), Double::sum);
        }
        if (query.hybrid()) {
            for (int i = 0; i < bm25Ranked.size(); i++) {
                rrf.merge(bm25Ranked.get(i).id(), 1.0 / (60 + i + 1), Double::sum);
            }
        }
        normalize(rrf);

        // 重排加权：融合分/向量分/BM25 分/词覆盖/标题命中按权重相加
        Map<String, Double> finalScore = new HashMap<>();
        for (Chunk c : scope) {
            double base = rrf.getOrDefault(c.id(), 0.0);
            double v = vector.getOrDefault(c.id(), 0.0);
            double b = bm25.getOrDefault(c.id(), 0.0);
            double coverage = coverage(qTokens, tokenize(c.title() + " " + c.content()));
            double titleHit = containsIgnoreCase(rewritten, c.title()) ? 1.0 : 0.0;
            double score = query.rerank()
                    ? base * 0.42 + v * 0.18 + b * 0.18 + coverage * 0.16 + titleHit * 0.06
                    : base * 0.6 + v * 0.25 + b * 0.15;
            // 查询词全部被停用词过滤掉时，退化为纯向量相似度打分
            if (qTokens.isEmpty()) {
                score = 0.5 + v * 0.5;
            }
            finalScore.put(c.id(), score);
        }

        int topK = query.topK() <= 0 ? 5 : query.topK();
        return scope.stream()
                .sorted((a, b) -> Double.compare(finalScore.getOrDefault(b.id(), 0.0), finalScore.getOrDefault(a.id(), 0.0)))
                .limit(topK)
                .map(c -> new RetrievedChunk(c.id(), c.docId(), c.docName(), c.kbId(), c.kbName(),
                        c.page(), c.title(), c.content(), round(finalScore.getOrDefault(c.id(), 0.0)),
                        round(vector.getOrDefault(c.id(), 0.0)), round(bm25.getOrDefault(c.id(), 0.0))))
                .toList();
    }

    // ---------------------------------------------------------------- mutation

    /**
     * 上传文档：按 480 字切片、60 字重叠切分正文，生成片段并回写知识库统计。
     *
     * @param kbId     目标知识库 ID
     * @param name     文档名
     * @param type     文件类型，为空默认 PDF
     * @param content  正文；为空时使用占位正文
     * @param owner    负责人
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @param ip       来源 IP（审计用）
     * @return 新建文档的元信息
     * @throws IllegalArgumentException 知识库不存在时抛出
     */
    public Map<String, Object> upload(String kbId, String name, String type, String content,
                                      String owner, String tenantId, String actor, String ip) {
        Map<String, Object> kb = base(kbId).orElseThrow(() -> new IllegalArgumentException("知识库不存在: " + kbId));
        // 未提供正文时生成占位内容，保证切片与检索流程可演示
        String text = content == null || content.isBlank()
                ? "本文档由控制台上传，待解析正文。" + name + " 适用于教学实训场景，包含操作步骤、注意事项与常见问题。"
                : content;
        // 切片参数：单块 480 字、块间重叠 60 字
        List<String> parts = split(text, 480, 60);
        String docId = Ids.shortId("D", 8);
        Map<String, Object> doc = of("id", docId, "kbId", kbId, "kbName", kb.get("name"), "name", name,
                "type", type == null ? "PDF" : type, "size", "1.2 MB", "pages", parts.size(),
                "chunkCount", parts.size(), "status", "已就绪", "updatedAt", LocalDateTime.now().format(TS),
                "owner", owner, "version", "v1", "coverage", 100.0, "tags", list("新上传"),
                "parseEngine", "PyMuPDF + 版面还原",
                "checksum", "sha256:" + Integer.toHexString((name + text).hashCode()) + "1a2b",
                "previewUrl", "minio://edu-agent/kb/" + docId + "/" + name,
                "expireAt", LocalDateTime.now().plusMinutes(15).format(TS));
        documents.add(0, doc);
        // 逐片入库：页码用片序号近似，标题带“第 n 段”便于引用定位
        for (int i = 0; i < parts.size(); i++) {
            chunks.add(new Chunk("CK-" + docId + "-" + (i + 1), docId, name, kbId,
                    String.valueOf(kb.get("name")), i + 1, name + " · 第 " + (i + 1) + " 段", parts.get(i)));
        }
        // 同步知识库统计：文档数 +1，片段与向量数按切片数量累加
        kb.put("docCount", intOf(kb.get("docCount")) + 1);
        kb.put("chunkCount", intOf(kb.get("chunkCount")) + parts.size());
        kb.put("vectorCount", intOf(kb.get("vectorCount")) + parts.size());
        kb.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "KB_IMPORT",
                "knowledge_document", docId, "上传文档《" + name + "》至 " + kb.get("name"),
                ip, "成功", LocalDateTime.now().format(TS)));
        return doc;
    }

    /**
     * 重建文档索引（演示中仅把状态置为已就绪并刷新时间）。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @return 更新后的文档
     * @throws IllegalArgumentException 文档不存在时抛出
     */
    public Map<String, Object> reindex(String docId, String tenantId, String actor) {
        Map<String, Object> doc = documents.stream().filter(d -> docId.equals(d.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("文档不存在: " + docId));
        doc.put("status", "已就绪");
        doc.put("updatedAt", LocalDateTime.now().format(TS));
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "KB_REINDEX",
                "knowledge_document", docId, "重建索引：" + doc.get("name"), "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
        return doc;
    }

    /**
     * 删除文档：同时移除其全部片段，并按片段数回退知识库统计（下限为 0）。
     *
     * @param docId    文档 ID
     * @param tenantId 租户 ID（审计用）
     * @param actor    操作人（审计用）
     * @throws IllegalArgumentException 文档不存在时抛出
     */
    public void deleteDoc(String docId, String tenantId, String actor) {
        Map<String, Object> doc = documents.stream().filter(d -> docId.equals(d.get("id"))).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("文档不存在: " + docId));
        documents.remove(doc);
        // 连带删除该文档的所有片段，避免检索到孤儿引用
        chunks.removeIf(c -> docId.equals(c.docId()));
        // 回写知识库统计：用 Math.max(0, ...) 防止出现负值
        base(String.valueOf(doc.get("kbId"))).ifPresent(kb -> {
            kb.put("docCount", Math.max(0, intOf(kb.get("docCount")) - 1));
            kb.put("chunkCount", Math.max(0, intOf(kb.get("chunkCount")) - intOf(doc.get("chunkCount"))));
            kb.put("vectorCount", Math.max(0, intOf(kb.get("vectorCount")) - intOf(doc.get("chunkCount"))));
        });
        auditPort.record(new AuditRecord(Ids.of("AUD"), tenantId, actor, "operator", "KB_DELETE",
                "knowledge_document", docId, "删除文档：" + doc.get("name"), "127.0.0.1", "成功",
                LocalDateTime.now().format(TS)));
    }

    /**
     * 文档下拉选项。
     *
     * @return 含 id、名称、知识库与页数的列表
     */
    public List<Map<String, Object>> docOptions() {
        return documents.stream().map(d -> of("id", d.get("id"), "name", d.get("name"),
                "kbId", d.get("kbId"), "pages", d.get("pages"))).toList();
    }

    /**
     * 按 ID 查找知识库。
     *
     * @param kbId 知识库 ID
     * @return 命中返回知识库 Map，否则空 Optional
     */
    private java.util.Optional<Map<String, Object>> base(String kbId) {
        return bases.stream().filter(b -> kbId.equals(b.get("id"))).findFirst();
    }

    // ---------------------------------------------------------------- retrieval internals

    /**
     * 查询改写：通过同义词表把口语化表达扩展为教材术语，提升召回率。
     *
     * @param query 原始查询，可为 null
     * @return 追加了同义术语后的查询（原查询保留）
     */
    public static String rewrite(String query) {
        if (query == null) {
            return "";
        }
        String q = query;
        // 每对为“口语表达 → 教材检索词”，命中即在原查询后追加检索词，不替换原文
        String[][] synonyms = {
                {"电机不转", "伺服电机 复位 故障"}, {"电机老是不转", "伺服电机 复位 故障"},
                {"复位不了", "伺服电机 复位 失败"}, {"老报警", "驱动器 报警 故障码"},
                {"对刀", "数控机床 对刀 刀补"}, {"温度不稳", "DCS 温控 回路 PID"},
                {"输液", "静脉输液 操作 评分"}, {"打针", "静脉输液 穿刺"},
                {"危险品", "危化品 储存 应急"}, {"迟到", "实训课 考勤 补训"},
                {"出勤", "实训课 考勤 出勤率"}, {"多少分", "评分 量表 分值"}
        };
        for (String[] pair : synonyms) {
            if (q.contains(pair[0])) {
                q = q + " " + pair[1];
            }
        }
        return q;
    }

    /**
     * BM25 打分（k1=1.2、b=0.75，使用标准 IDF 公式）。
     *
     * @param scope   参与打分的片段范围
     * @param qTokens 查询词元集合
     * @return 片段 ID → BM25 分数
     */
    private Map<String, Double> bm25(List<Chunk> scope, Set<String> qTokens) {
        Map<String, Double> scores = new HashMap<>();
        // 无有效查询词时不打分，交由向量召回兜底
        if (qTokens.isEmpty()) {
            return scores;
        }
        // 平均文档长度，作为长度归一化基准
        double totalLen = scope.stream().mapToInt(c -> tokenize(c.content()).size()).sum();
        double avg = Math.max(1, totalLen / scope.size());
        // 统计文档频率 df：只统计查询词，降低计算量
        Map<String, Integer> df = new HashMap<>();
        List<Set<String>> docTokens = new ArrayList<>();
        for (Chunk c : scope) {
            Set<String> t = tokenize(c.title() + " " + c.content());
            docTokens.add(t);
            for (String token : qTokens) {
                if (t.contains(token)) {
                    df.merge(token, 1, Integer::sum);
                }
            }
        }
        // BM25 经典参数：k1 控制词频饱和，b 控制文档长度归一化强度
        double k1 = 1.2;
        double b = 0.75;
        for (int i = 0; i < scope.size(); i++) {
            Chunk c = scope.get(i);
            List<String> tokens = new ArrayList<>(tokenize(c.content()));
            int dl = tokens.size();
            double score = 0;
            for (String token : qTokens) {
                // 计算该词在当前片段的词频 tf
                int tf = 0;
                for (String t : tokens) {
                    if (t.equals(token)) {
                        tf++;
                    }
                }
                if (tf == 0) {
                    continue;
                }
                int n = scope.size();
                int dfi = df.getOrDefault(token, 0);
                // IDF：出现越少的词权重越高
                double idf = Math.log(1 + (n - dfi + 0.5) / (dfi + 0.5));
                score += idf * tf * (k1 + 1) / (tf + k1 * (1 - b + b * dl / avg));
            }
            scores.put(c.id(), score);
        }
        return scores;
    }

    /**
     * 分词：英文按词、中文按“单字 + 二元组”切分，并过滤停用词。
     *
     * @param text 输入文本，可为 null
     * @return 去重后的词元集合（保持插入顺序）
     */
    private Set<String> tokenize(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null) {
            return tokens;
        }
        String lower = text.toLowerCase();
        // 英文与数字：长度大于 1 才保留，过滤单字母噪声
        Matcher m = ASCII_WORD.matcher(lower);
        while (m.find()) {
            if (m.group().length() > 1) {
                tokens.add(m.group());
            }
        }
        Matcher cjk = CJK_RUN.matcher(lower);
        while (cjk.find()) {
            String run = cjk.group();
            // 中文二元组：提升短语匹配精度
            for (int i = 0; i < run.length() - 1; i++) {
                String bigram = run.substring(i, i + 2);
                if (!STOP.contains(bigram)) {
                    tokens.add(bigram);
                }
            }
            // 中文单字：补足短查询的召回
            for (String w : run.split("")) {
                if (!w.isBlank() && !STOP.contains(w)) {
                    tokens.add(w);
                }
            }
        }
        // 二次清理：单字若属于停用词再移除
        tokens.removeIf(t -> t.length() == 1 && STOP.contains(t));
        return tokens;
    }

    /**
     * 确定性哈希嵌入：把词元哈希到 256 维稠密向量并归一化。
     * 仅用于演示，性质接近随机投影；生产环境改用 BGE-M3。
     *
     * @param text 输入文本
     * @return 归一化后的 256 维向量
     */
    public float[] embed(String text) {
        int dim = 256;
        float[] vec = new float[dim];
        Set<String> tokens = tokenize(text);
        for (String token : tokens) {
            int h = token.hashCode();
            // 哈希取模决定维度，正负号由哈希奇偶决定，避免向量同向堆叠
            int idx = Math.floorMod(h, dim);
            float weight = 1.0f + Math.min(3, token.length() - 1) * 0.25f;
            vec[idx] += (h % 2 == 0 ? weight : -weight);
        }
        // L2 归一化，使后续内积等价于余弦相似度
        double norm = 0;
        for (float v : vec) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < dim; i++) {
                vec[i] /= (float) norm;
            }
        }
        return vec;
    }

    /**
     * 余弦相似度（向量已归一化，故直接取内积，负值截断为 0）。
     *
     * @param a 向量 a
     * @param b 向量 b
     * @return 0~1 的相似度
     */
    private double cosine(float[] a, float[] b) {
        double dot = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            dot += a[i] * b[i];
        }
        return Math.max(0, dot);
    }

    /**
     * 将分数按最大值归一化到 0~1（就地修改）。
     *
     * @param scores 待归一化的分数表
     */
    private void normalize(Map<String, Double> scores) {
        double max = scores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (max > 0) {
            scores.replaceAll((k, v) -> v / max);
        }
    }

    /**
     * 查询词在片段内容中的覆盖率。
     *
     * @param query   查询词元集合
     * @param content 内容词元集合
     * @return 命中比例（0~1）；查询为空时返回 0
     */
    private double coverage(Set<String> query, Set<String> content) {
        if (query.isEmpty()) {
            return 0;
        }
        long hit = query.stream().filter(content::contains).count();
        return (double) hit / query.size();
    }

    /**
     * 忽略大小写的包含判断。
     *
     * @param text 被查找文本
     * @param part 待查找子串
     * @return 是否包含；part 为空时返回 false
     */
    private boolean containsIgnoreCase(String text, String part) {
        if (part == null || part.isBlank()) {
            return false;
        }
        return text.toLowerCase().contains(part.toLowerCase());
    }

    /**
     * 按固定窗口与重叠长度切分文本。
     *
     * @param text    待切分文本
     * @param size    单块最大字符数
     * @param overlap 相邻块重叠字符数
     * @return 文本块列表
     */
    List<String> split(String text, int size, int overlap) {
        List<String> parts = new ArrayList<>();
        String clean = text.replace("\r", "");
        // 步进 = 窗口大小 - 重叠大小，至少为 1 防止死循环
        int step = Math.max(1, size - overlap);
        for (int i = 0; i < clean.length(); i += step) {
            int end = Math.min(clean.length(), i + size);
            parts.add(clean.substring(i, end));
            // 已到文本末尾则结束，避免产生重复尾块
            if (end >= clean.length()) {
                break;
            }
        }
        return parts;
    }

    /**
     * 安全取整型值。
     *
     * @param value 原始值
     * @return 数值型返回值，其他类型返回 0
     */
    private static int intOf(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    /**
     * 保留 4 位小数的四舍五入。
     *
     * @param v 原始值
     * @return 四舍五入后的值
     */
    private static double round(double v) {
        return Math.round(v * 10000d) / 10000d;
    }
}
