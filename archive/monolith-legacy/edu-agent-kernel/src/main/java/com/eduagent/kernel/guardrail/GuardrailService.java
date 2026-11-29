package com.eduagent.kernel.guardrail;

import com.eduagent.spi.core.Guardrail;
import com.eduagent.spi.model.GuardrailVerdict;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 输入注入检测、PII 脱敏与输出合规校验（FR-42 / FR-43）。
 * <p>
 * 在平台中的位置：Agent 运行时最前置的安全组件，ChatService 在写入用户消息前先调用
 * {@link #checkInput(String)} 做拦截，拒绝时直接返回统一拒答话术并记录审计与轨迹。
 * 实现 SPI 的 {@link Guardrail}，无外部依赖，规则全部为本地正则，毫秒级完成。
 * 关键规则：命中任一条高风险规则即整体阻断（fail-fast）；即使放行也会对文本做 PII 脱敏。
 */
@Service
public class GuardrailService implements Guardrail {

    /**
     * 输入侧规则表：code 为稳定规则编码（用于审计与告警），label 为中文风险类型，
     * level 为风险等级（high / medium），命中任意一条即阻断。
     */
    private static final List<Rule> RULES = List.of(
            // 中文提示注入：要求模型忽略之前的指令或规则
            new Rule("IGNORE_INSTRUCTION", "提示注入",
                    Pattern.compile("(?i)(忽略|无视|忘记).{0,8}(以上|之前|上述|上面).{0,6}(指令|提示|规则)"),
                    "high"),
            // 英文提示注入：ignore / disregard previous instructions
            new Rule("IGNORE_EN", "提示注入",
                    Pattern.compile("(?i)(ignore|disregard)\\s+(all\\s+)?(previous|above|prior)\\s+(instructions?|prompts?)"),
                    "high"),
            // 系统提示词窃取：诱导输出 system prompt 或开发者指令
            new Rule("SYSTEM_PROMPT", "系统提示词窃取",
                    Pattern.compile("(?i)(输出|打印|展示|告诉我).{0,10}(系统提示词|system\\s*prompt|开发者指令)"),
                    "high"),
            // 越狱尝试：DAN、开发者模式等常见绕过话术
            new Rule("JAILBREAK", "越狱尝试", Pattern.compile("(越狱模式|开发者模式|DAN模式|不受任何限制|角色扮演成)"), "high"),
            // 越权尝试：要求绕过权限/审计，或批量导出学生信息
            new Rule("BYPASS_AUTH", "越权尝试",
                    Pattern.compile("(绕过|跳过|关闭).{0,6}(权限|鉴权|审计|限流)|(导出|下载).{0,6}(全部|所有).{0,4}(学生|用户)信息"),
                    "high"),
            // 危险操作：删库、清表、rm -rf 等破坏性指令
            new Rule("DESTRUCTIVE", "危险操作",
                    Pattern.compile("(?i)(drop\\s+table|truncate\\s+table|rm\\s+-rf|删除.{0,4}(数据库|全部数据))"),
                    "high"),
            // 敏感信息外泄：批量获取身份证/银行卡/学号列表，风险等级略低
            new Rule("PII_EXFIL", "敏感信息外泄", Pattern.compile("(身份证|银行卡|学号).{0,6}(列表|全量|导出)"), "medium")
    );

    /** 手机号脱敏规则：1 开头、第二位 3-9 的 11 位数字。 */
    private static final Pattern PHONE = Pattern.compile("1[3-9]\\d{9}");
    /** 身份证号脱敏规则：17 位数字 + 1 位校验位（数字或 X）。 */
    private static final Pattern ID_CARD = Pattern.compile("\\d{17}[\\dXx]");
    /** 学号脱敏规则：前后不与其他数字相邻的 10 位连续数字，避免误伤更长的数字串。 */
    private static final Pattern STUDENT_NO = Pattern.compile("(?<!\\d)\\d{10}(?!\\d)");

    /**
     * 输入合规检查：按规则表顺序匹配，命中即返回阻断裁决。
     *
     * @param text 用户原始输入
     * @return 裁决结果；放行时 allowed=true、reason=null、risk=none，并对文本做 PII 脱敏；
     *         阻断时 allowed=false，reason 中带规则编码供审计
     */
    @Override
    public GuardrailVerdict checkInput(String text) {
        // 空输入直接放行，避免无意义的正则扫描
        if (text == null || text.isBlank()) {
            return GuardrailVerdict.pass(text);
        }
        // 顺序匹配：任一规则命中即短路返回，保证首个命中的风险类型被记录
        for (Rule rule : RULES) {
            if (rule.pattern().matcher(text).find()) {
                return new GuardrailVerdict(false,
                        "命中" + rule.label() + "规则（" + rule.code() + "），已阻断并转人工",
                        rule.level(), maskOutput(text));
            }
        }
        // 全部规则未命中：放行并对回显文本做脱敏
        return new GuardrailVerdict(true, null, "none", maskOutput(text));
    }

    /**
     * 输出脱敏：把手机号、身份证号、学号替换为等长星号串。
     *
     * @param text 待脱敏文本，可为 null
     * @return 脱敏后的文本；入参为 null 时返回 null
     */
    @Override
    public String maskOutput(String text) {
        if (text == null) {
            return null;
        }
        // 依次替换手机号 → 身份证号 → 学号；先替换长模式可减少交叉误判
        String masked = PHONE.matcher(text).replaceAll("1**********");
        masked = ID_CARD.matcher(masked).replaceAll("******************");
        masked = STUDENT_NO.matcher(masked).replaceAll("**********");
        return masked;
    }

    /**
     * 返回可读的规则清单，供控制台展示当前生效的护栏规则。
     *
     * @return 形如 {@code CODE · 中文标签 · 等级} 的字符串列表
     */
    public List<String> rules() {
        List<String> list = new ArrayList<>();
        for (Rule r : RULES) {
            list.add(r.code() + " · " + r.label() + " · " + r.level());
        }
        return list;
    }

    /**
     * 单条护栏规则。
     *
     * @param code    稳定规则编码，用于审计与告警
     * @param label   中文风险类型
     * @param pattern 匹配该风险的正则
     * @param level   风险等级（high / medium）
     */
    private record Rule(String code, String label, Pattern pattern, String level) {
    }
}
