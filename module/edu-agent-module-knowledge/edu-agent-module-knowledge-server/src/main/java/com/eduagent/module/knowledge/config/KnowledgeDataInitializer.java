package com.eduagent.module.knowledge.config;

import com.eduagent.module.knowledge.dal.dataobject.KnowledgeBaseDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeDocDO;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeBaseMapper;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeChunkMapper;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeDocMapper;
import com.eduagent.module.knowledge.enums.KnowledgeDocStatusEnum;
import com.eduagent.module.knowledge.manager.TextAnalyzer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识模块演示数据初始化器。
 *
 * <p>启动时逐表检查：知识库、文档、切片任一表为空则写入旧版硬编码的演示数据，
 * 保证接口内容与迁移前一致；已存在数据时不做任何改动。统计字段不在此写死，
 * 接口调用时由数据库中真实的文档与切片行数聚合得到。</p>
 */
@Component
public class KnowledgeDataInitializer implements ApplicationRunner {

    /** 日志记录器。 */
    private static final Logger log = LoggerFactory.getLogger(KnowledgeDataInitializer.class);

    /** 知识库 Mapper。 */
    private final KnowledgeBaseMapper baseMapper;

    /** 文档 Mapper。 */
    private final KnowledgeDocMapper docMapper;

    /** 切片 Mapper。 */
    private final KnowledgeChunkMapper chunkMapper;

    /**
     * 构造函数，注入 Mapper。
     *
     * @param baseMapper  知识库 Mapper
     * @param docMapper   文档 Mapper
     * @param chunkMapper 切片 Mapper
     */
    public KnowledgeDataInitializer(KnowledgeBaseMapper baseMapper, KnowledgeDocMapper docMapper,
                                    KnowledgeChunkMapper chunkMapper) {
        this.baseMapper = baseMapper;
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
    }

    /**
     * 执行初始化。
     *
     * @param args 启动参数
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isEmpty(baseMapper.selectCount(null))) {
            initBases();
        }
        // 文档表为空时才写入演示文档与切片，避免与已有主键冲突
        if (isEmpty(docMapper.selectCount(null))) {
            initDocuments();
        }
        log.info("知识库演示数据检查完成：知识库 {}、文档 {}、切片 {}",
                baseMapper.selectCount(null), docMapper.selectCount(null), chunkMapper.selectCount(null));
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

    /**
     * 写入 5 个演示知识库。
     */
    private void initBases() {
        base("KB-01", "机电实训教材库", "理论教学",
                "覆盖伺服系统、数控机床、PLC 与机电一体化课程的教材、实验指导书与图册。",
                "3.8 GB", 87.4, "已就绪", "2026-11-28 09:12", "教研中心 · 王珂", "本租户教师与学生");
        base("KB-02", "虚拟仿真操作手册", "仿真实训",
                "仿真平台学生端操作、设备手册、故障码表与标准作业流程。",
                "2.1 GB", 82.1, "已就绪", "2026-11-27 18:40", "实训中心 · 陈立", "本租户教师与学生");
        base("KB-03", "护理实训规范库", "护理实训",
                "静脉输液、无菌操作、生命体征测量等护理实训评分量表与操作规范。",
                "1.4 GB", 91.2, "已就绪", "2026-11-26 15:22", "护理学院 · 顾雯", "护理学院教师与学生");
        base("KB-04", "危化品与实验室安全", "安全合规",
                "危化品分类储存、应急处置、实验室准入与安全检查制度。",
                "860 MB", 94.6, "已就绪", "2026-11-25 11:08", "安全办 · 周敏", "全租户只读");
        base("KB-05", "教务制度与流程", "教务管理",
                "实训课考勤、补训、成绩评定、设备借用等教务制度与常见问答。",
                "320 MB", 78.8, "索引中", "2026-11-28 08:30", "教务处 · 沈舟", "本租户教师与教务");
    }

    /**
     * 构造并写入知识库。
     */
    private void base(String id, String name, String scene, String description, String size, double coverage,
                      String status, String updatedAt, String owner, String permission) {
        KnowledgeBaseDO base = new KnowledgeBaseDO();
        base.setId(id);
        base.setName(name);
        base.setScene(scene);
        base.setDescription(description);
        base.setSize(size);
        base.setCoverage(coverage);
        base.setEmbedding("BGE-M3 · 1024d");
        base.setRerank("bge-reranker-v2-m3");
        base.setStatus(status);
        base.setUpdatedAt(updatedAt);
        base.setOwner(owner);
        base.setPermission(permission);
        base.setChunkSize(512);
        base.setOverlap(64);
        baseMapper.insert(base);
    }

    /**
     * 写入 10 篇演示文档及其切片。
     */
    private void initDocuments() {
        Map<String, String> kbNames = new HashMap<>();
        for (KnowledgeBaseDO base : baseMapper.selectList(null)) {
            kbNames.put(base.getId(), base.getName());
        }

        // D-1001：伺服电机故障排查，含 3 个片段（故障树、标准步骤、AL.32 处理）
        doc(kbNames, "D-1001", "KB-01", "伺服电机复位故障排查手册", "PDF", "12.4 MB", 42,
                "2026-11-27 16:20", "王珂", "v3", 96.4, "故障排查,伺服,引用密集",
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

        // D-1002：DCS 温控回路实验指导书
        doc(kbNames, "D-1002", "KB-01", "DCS 温控回路实验指导书", "PDF", "8.6 MB", 36,
                "2026-11-26 10:05", "陈立", "v5", 92.8, "DCS,PID,实验指导",
                "实验三 PID 参数整定", 18,
                "温控回路采用 PID 控制，整定顺序为先比例、再积分、最后微分。先将积分时间置最大、微分置零，" +
                        "比例带由 20% 逐步减小至系统出现 1/4 衰减振荡，此时记录临界比例度；积分时间取临界周期的 0.5 倍，" +
                        "微分时间取积分时间的 0.125 倍。整定过程中每次修改参数后应等待 2 个完整振荡周期再观察曲线。" +
                        "若温度超调超过设定值的 15%，应适当增大比例带并减小积分作用。",
                "实验三 数据记录要求", 24,
                "每组需记录设定值、初始温度、稳态误差、超调量、调节时间与衰减比，并导出趋势曲线截图。" +
                        "数据记录表必须包含采样时间戳，采样周期为 5 秒。实验结束后将曲线与参数写入实验报告，教师按评分量表逐项打分。");

        // D-1003：数控机床对刀 SOP
        doc(kbNames, "D-1003", "KB-01", "数控机床对刀标准作业流程 SOP", "DOCX", "5.2 MB", 24,
                "2026-11-25 14:32", "王珂", "v2", 89.5, "数控,对刀,SOP",
                "对刀标准作业流程", 6,
                "对刀流程：回参考点，确认机床坐标系；装夹工件并清洁定位面；选择基准刀并安装到主轴；" +
                        "以 800 r/min 试切端面，记录 Z 向坐标；试切外圆，记录 X 向坐标；将测量值输入刀补表并调用 G43 验证。" +
                        "对刀完成后必须进行空运行验证，确认刀具轨迹与工件余量无干涉。",
                "刀补输入与验证", 11,
                "刀补表输入时注意刀尖半径补偿方向 G41/G42 与走刀方向一致。首件加工前执行单段运行，进给倍率降至 25%。" +
                        "若出现尺寸偏差，优先复查对刀点与刀补号是否对应，再检查工件坐标系是否被误改。");

        // D-1004：PLC 梯形图编程规范
        doc(kbNames, "D-1004", "KB-01", "PLC 梯形图编程规范", "PDF", "9.1 MB", 58,
                "2026-11-24 09:18", "王珂", "v4", 90.2, "PLC,编程规范",
                "常见编程错误", 33,
                "梯形图常见错误包括双线圈输出、上升沿指令使用不当、定时器重复使用与扫描周期估算错误。" +
                        "同一输出线圈在一个程序块中只能出现一次；上升沿应使用边沿存储位，避免每个扫描周期都触发。" +
                        "定时器编号不得在多个子程序中复用；复杂逻辑应拆分为功能块并添加注释。",
                "程序调试与在线监控", 41,
                "调试时先进行离线语法检查，再下载到仿真 PLC 验证。在线监控应观察关键变量与扫描周期，修改程序前备份原工程。" +
                        "下载程序必须处于设备停止状态，并在实训教师确认后执行。");

        // D-1005：机电一体化实训安全须知
        doc(kbNames, "D-1005", "KB-01", "机电一体化实训安全须知", "DOCX", "2.4 MB", 12,
                "2026-11-20 10:00", "陈立", "v1", 97.1, "安全须知",
                "实训前安全检查", 3,
                "进入实训室必须穿着工作服与绝缘鞋，长发束起，禁止佩戴手表与戒指。开机前检查急停按钮、安全门与接地线。" +
                        "设备运行中禁止将手伸入运动部件区域，异常声响或异味应立即按下急停并报告教师。",
                "设备异常处置", 9,
                "设备出现冒烟、异响、漏电时，第一时间按下急停并切断总电源，疏散周边人员，禁止自行拆卸。" +
                        "由实训教师填写设备故障单并联系维修人员，故障未排除前不得重新上电。");

        // D-2001：工业机器人安全操作规程
        doc(kbNames, "D-2001", "KB-02", "工业机器人安全操作规程", "PDF", "6.8 MB", 32,
                "2026-11-27 18:40", "陈立", "v2", 93.6, "机器人,安全",
                "运行前检查", 8,
                "工业机器人运行前检查：确认示教器急停有效、安全围栏门锁正常、工作区域无人、程序与工件匹配。" +
                        "手动模式下速度倍率不得超过 10%，进入工作区域必须按下示教器使能键并保持三点支撑。",
                "异常与碰撞处理", 21,
                "发生碰撞后立即松开使能键并按下急停，记录报警代码与碰撞位置，检查末端执行器与工件是否损坏。" +
                        "恢复前需低速点动验证各轴运动范围，确认无误后方可自动运行。");

        // D-2002：虚拟仿真平台学生端操作手册
        doc(kbNames, "D-2002", "KB-02", "虚拟仿真平台学生端操作手册", "PDF", "4.2 MB", 28,
                "2026-11-26 16:12", "陈立", "v3", 95.2, "仿真平台,学生端",
                "进入实验与设备连接", 5,
                "登录仿真平台后进入我的课程，选择实验项目并点击开始实验。首次进入需完成安全测评，得分 80 分以上方可操作设备。" +
                        "设备连接成功后，右侧状态栏显示电压、转速、温度与故障码，数据刷新周期为 1 秒。",
                "实验保存与提交", 19,
                "实验过程中系统每 30 秒自动保存快照，学生也可手动保存。完成实验后点击提交，系统生成实验报告草稿，" +
                        "教师批阅后可在成绩中心查看得分与评语。");

        // D-3001：静脉输液操作评分量表
        doc(kbNames, "D-3001", "KB-03", "静脉输液操作评分量表", "DOCX", "3.6 MB", 18,
                "2026-11-26 15:22", "顾雯", "v4", 94.8, "护理,评分量表",
                "评分项目与分值", 4,
                "静脉输液操作评分共 100 分：核对与解释 10 分，用物准备 10 分，穿刺前消毒 15 分，静脉穿刺 25 分，" +
                        "固定与调速 15 分，健康教育 10 分，操作后处理 10 分，人文关怀 5 分。" +
                        "任一无菌原则错误直接扣 20 分并记录为关键缺陷。",
                "常见扣分点", 9,
                "常见扣分点：未双人核对、消毒范围不足 8 cm、穿刺角度过大、未一次排气成功、调速未观察滴速、" +
                        "未告知患者注意事项。评分时需同时记录操作时间，超过 12 分钟按超时扣 5 分。");

        // D-3002：无菌操作实训规范
        doc(kbNames, "D-3002", "KB-03", "无菌操作实训规范", "PDF", "5.4 MB", 26,
                "2026-11-25 09:44", "顾雯", "v2", 92.4, "无菌操作,护理",
                "无菌操作原则", 6,
                "无菌操作原则：无菌物品与非无菌物品分开放置；无菌包外注明名称与灭菌日期；打开无菌包后有效期为 24 小时；" +
                        "取用无菌物品须使用无菌持物钳；手臂不可跨越无菌区；怀疑物品污染即视为污染。",
                "无菌手套穿戴", 13,
                "戴无菌手套前先洗手并擦干，打开手套包，一手捏住手套翻折处戴入，另一手插入手套翻折内面戴入。" +
                        "戴好后将翻折处翻转套住袖口，检查有无破损，并用无菌生理盐水冲洗滑石粉。");

        // D-4001：危化品储存与应急处置规范
        doc(kbNames, "D-4001", "KB-04", "危化品储存与应急处置规范", "PDF", "7.2 MB", 64,
                "2026-11-25 11:08", "周敏", "v3", 96.1, "危化品,应急",
                "分类储存要求", 12,
                "危化品必须按氧化性、易燃性、腐蚀性、毒性分类分区储存，禁忌物料不得混放。储存柜应通风良好，" +
                        "温度不高于 30℃，并配备防泄漏托盘与洗眼器。每季度盘点一次，账物相符率达到 100%。",
                "泄漏应急处置", 28,
                "发生泄漏时立即疏散无关人员，佩戴防毒面具与耐酸碱手套，关闭泄漏源并用吸附棉围堵。" +
                        "少量泄漏可用沙土吸附后收集到专用容器，大量泄漏立即上报安全办并启动应急预案，禁止用水直接冲洗。");

        // D-5001：实训课考勤与补训管理办法
        doc(kbNames, "D-5001", "KB-05", "实训课考勤与补训管理办法", "DOCX", "1.8 MB", 10,
                "2026-11-28 08:30", "沈舟", "v2", 88.6, "考勤,补训",
                "考勤规则", 3,
                "实训课考勤采用人脸识别与教师点名双重确认。迟到 10 分钟以内记迟到，超过 10 分钟记缺勤。" +
                        "缺勤学时达到课程总学时 1/3 的学生不得参加期末考核，需完成补训后方可获得考核资格。",
                "补训申请流程", 6,
                "学生因病因事缺勤，应在 3 个工作日内通过教务系统提交补训申请，附请假条或医院证明。" +
                        "教师审批后安排补训时段，补训完成后由教师录入补训成绩，系统自动恢复考核资格。");

        // D-5002：实训成绩评定实施细则
        doc(kbNames, "D-5002", "KB-05", "实训成绩评定实施细则", "PDF", "2.2 MB", 14,
                "2026-11-24 13:10", "沈舟", "v1", 90.4, "成绩,评定",
                "成绩构成", 5,
                "实训成绩由过程性考核 40%、操作考核 40%、实训报告 20% 构成。过程性考核包括考勤、课堂表现与阶段任务；" +
                        "操作考核按评分量表现场打分；实训报告按完整性、规范性与反思深度评分。",
                "缓考与重修", 11,
                "因故不能参加操作考核的学生可申请缓考，需在考核前 3 个工作日提交申请。成绩不合格者可参加一次补考，" +
                        "补考仍不合格需重修课程，重修成绩最高记 60 分。");
    }

    /**
     * 写入一篇文档及其切片。
     *
     * @param sections 变长参数，按“标题、页码、正文”三元组重复
     */
    private void doc(Map<String, String> kbNames, String docId, String kbId, String name, String type, String size,
                     int pages, String updatedAt, String owner, String version, double coverage, String tags,
                     Object... sections) {
        String kbName = kbNames.getOrDefault(kbId, kbId);
        KnowledgeDocDO doc = new KnowledgeDocDO();
        doc.setId(docId);
        doc.setKbId(kbId);
        doc.setKbName(kbName);
        doc.setName(name);
        doc.setType(type);
        doc.setSize(size);
        doc.setPages(pages);
        doc.setStatus(KnowledgeDocStatusEnum.READY.getLabel());
        doc.setUpdatedAt(updatedAt);
        doc.setOwner(owner);
        doc.setVersion(version);
        doc.setCoverage(coverage);
        doc.setTags(tags);
        doc.setParseEngine("PyMuPDF + 版面还原");
        doc.setChecksum("sha256:" + Integer.toHexString((docId + name).hashCode()) + "e8c1");
        // 预览 URL 指向 MinIO，实际有效期由接口按当前时间生成
        doc.setPreviewUrl("minio://edu-agent/kb/" + docId + "/" + name + "." + type.toLowerCase());
        docMapper.insert(doc);

        // 每 3 个参数构成一个切片：标题、页码、正文
        int index = 0;
        for (int i = 0; i + 2 < sections.length; i += 3) {
            index++;
            String title = String.valueOf(sections[i]);
            int page = (int) sections[i + 1];
            String content = String.valueOf(sections[i + 2]);
            KnowledgeChunkDO chunk = new KnowledgeChunkDO();
            chunk.setId("CK-" + docId + "-" + index);
            chunk.setDocId(docId);
            chunk.setKbId(kbId);
            chunk.setKbName(kbName);
            chunk.setDocName(name);
            chunk.setChunkIndex(index);
            chunk.setPage(page);
            chunk.setTitle(title);
            chunk.setContent(content);
            chunk.setTokens(TextAnalyzer.tokenCount(content));
            chunkMapper.insert(chunk);
        }
    }
}
