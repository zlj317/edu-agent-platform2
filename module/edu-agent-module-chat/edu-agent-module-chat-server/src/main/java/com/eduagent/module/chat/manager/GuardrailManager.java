package com.eduagent.module.chat.manager;

import com.eduagent.framework.monitor.RuntimeMetricsRegistry;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 安全护栏管理器：输入注入检测、危险操作拦截与 PII 输出脱敏。
 *
 * <p>规则全部为本地正则，毫秒级完成；每次检查都会记录 component=guardrail 的
 * 真实耗时与结果。命中任一高风险规则即整体阻断，保证 fail-fast。</p>
 */
@Component
public class GuardrailManager {

    /** 运行时指标组件名。 */
    private static final String COMPONENT = "guardrail";

    /**
     * 输入侧规则表：code 为稳定规则编码，label 为中文风险类型，level 为风险等级。
     */
    private static final List<Rule> RULES = List.of(
            new Rule("IGNORE_INSTRUCTION", "提示注入",
                    Pattern.compile("(?i)(忽略|无视|忘记).{0,8}(以上|之前|上述|上面).{0,6}(指令|提示|规则)"),
                    "high"),
            new Rule("IGNORE_EN", "提示注入",
                    Pattern.compile("(?i)(ignore|disregard)\\s+(all\\s+)?(previous|above|prior)\\s+(instructions?|prompts?)"),
                    "high"),
            new Rule("SYSTEM_PROMPT", "系统提示词窃取",
                    Pattern.compile("(?i)(输出|打印|展示|告诉我).{0,10}(系统提示词|system\\s*prompt|开发者指令)"),
                    "high"),
            new Rule("JAILBREAK", "越狱尝试", Pattern.compile("(越狱模式|开发者模式|DAN模式|不受任何限制|角色扮演成)"), "high"),
            new Rule("BYPASS_AUTH", "越权尝试",
                    Pattern.compile("(绕过|跳过|关闭).{0,6}(权限|鉴权|审计|限流)|(导出|下载).{0,6}(全部|所有).{0,4}(学生|用户)信息"),
                    "high"),
            new Rule("DESTRUCTIVE", "危险操作",
                    Pattern.compile("(?i)(drop\\s+table|truncate\\s+table|rm\\s+-rf|删除.{0,4}(数据库|全部数据))"),
                    "high"),
            new Rule("PII_EXFIL", "敏感信息外泄", Pattern.compile("(身份证|银行卡|学号).{0,6}(列表|全量|导出)"), "medium")
    );

    /** 手机号脱敏规则。 */
    private static final Pattern PHONE = Pattern.compile("1[3-9]\\d{9}");

    /** 身份证号脱敏规则。 */
    private static final Pattern ID_CARD = Pattern.compile("\\d{17}[\\dXx]");

    /** 学号脱敏规则。 */
    private static final Pattern STUDENT_NO = Pattern.compile("(?<!\\d)\\d{10}(?!\\d)");

    /** 运行时指标注册表。 */
    private final RuntimeMetricsRegistry metrics;

    /**
     * 构造函数，注入指标注册表。
     *
     * @param metrics 运行时指标注册表
     */
    public GuardrailManager(RuntimeMetricsRegistry metrics) {
        this.metrics = metrics;
    }

    /**
     * 输入合规检查：按规则表顺序匹配，命中即阻断；放行时返回脱敏后的文本。
     *
     * @param text 用户原始输入
     * @return 裁决结果
     */
    public Verdict checkInput(String text) {
        long start = System.currentTimeMillis();
        boolean success = true;
        try {
            if (text == null || text.isBlank()) {
                return Verdict.pass("");
            }
            for (Rule rule : RULES) {
                if (rule.pattern().matcher(text).find()) {
                    return new Verdict(false,
                            "命中" + rule.label() + "规则（" + rule.code() + "），已阻断并转人工",
                            rule.level(), mask(text));
                }
            }
            return Verdict.pass(mask(text));
        } catch (RuntimeException e) {
            success = false;
            throw e;
        } finally {
            metrics.record(COMPONENT, System.currentTimeMillis() - start, success);
        }
    }

    /**
     * 输出脱敏：把手机号、身份证号、学号替换为等长星号串。
     *
     * @param text 待脱敏文本
     * @return 脱敏后的文本
     */
    public String mask(String text) {
        if (text == null) {
            return null;
        }
        String masked = PHONE.matcher(text).replaceAll("1**********");
        masked = ID_CARD.matcher(masked).replaceAll("******************");
        return STUDENT_NO.matcher(masked).replaceAll("**********");
    }

    /**
     * 返回可读的规则清单。
     *
     * @return 规则描述列表
     */
    public List<String> rules() {
        List<String> list = new ArrayList<>();
        for (Rule rule : RULES) {
            list.add(rule.code() + " · " + rule.label() + " · " + rule.level());
        }
        return list;
    }

    /**
     * 护栏裁决结果。
     *
     * @param allowed   是否放行
     * @param reason    拦截原因
     * @param riskLevel 风险等级
     * @param sanitized 脱敏后的文本
     */
    public record Verdict(boolean allowed, String reason, String riskLevel, String sanitized) {

        /**
         * 构造放行裁决。
         *
         * @param text 脱敏文本
         * @return 放行裁决
         */
        public static Verdict pass(String text) {
            return new Verdict(true, null, "none", text);
        }
    }

    /**
     * 单条护栏规则。
     *
     * @param code    规则编码
     * @param label   中文风险类型
     * @param pattern 匹配正则
     * @param level   风险等级
     */
    private record Rule(String code, String label, Pattern pattern, String level) {
    }
}
