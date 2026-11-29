package com.eduagent.module.knowledge.manager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 知识检索文本处理工具：分词、查询改写、确定性哈希嵌入、余弦相似度与文本切片。
 *
 * <p>分词规则：英文 / 数字按词切分（长度大于 1），中文按“单字 + 二元组”切分并过滤停用词；
 * 向量表示使用词元哈希到 256 维并做 L2 归一化，属于可解释的近似向量，生产环境可替换为 BGE-M3。</p>
 */
public final class TextAnalyzer {

    /** 英文 / 数字 / 下划线 / 点 / 连字符词元，长度大于 1 才计入。 */
    private static final Pattern ASCII_WORD = Pattern.compile("[a-zA-Z0-9_.-]+");

    /** 连续中文片段，用于切分为单字与二元组。 */
    private static final Pattern CJK_RUN = Pattern.compile("[\\u4e00-\\u9fa5]+");

    /** 中文停用词表：过滤口语化短语与虚词，避免拉低 BM25 区分度。 */
    private static final Set<String> STOP = Set.of(
            "的", "了", "是", "在", "和", "与", "及", "或", "怎么", "如何", "什么", "为什么", "请问", "一下",
            "这个", "那个", "可以", "需要", "应该", "问题", "我们", "你们", "老师", "同学", "帮我", "我想",
            "如果", "以及", "进行", "出现", "发生", "时候", "是否", "有没有", "怎么办");

    /** 哈希向量维度。 */
    private static final int VECTOR_DIM = 256;

    /**
     * 私有构造函数，禁止实例化（纯静态工具类）。
     */
    private TextAnalyzer() {
    }

    /**
     * 查询改写：把口语化表达扩展为教材检索词，命中即在原查询后追加术语。
     *
     * @param query 原始查询，可为 null
     * @return 追加同义术语后的查询
     */
    public static String rewrite(String query) {
        if (query == null) {
            return "";
        }
        String q = query;
        // 每对为“口语表达 → 教材检索词”，仅追加不替换，保留用户原始语义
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
     * 分词：英文按词、中文按“单字 + 二元组”切分，并过滤停用词。
     *
     * @param text 输入文本，可为 null
     * @return 去重后的词元集合（保持插入顺序）
     */
    public static Set<String> tokenize(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String lower = text.toLowerCase();
        Matcher ascii = ASCII_WORD.matcher(lower);
        while (ascii.find()) {
            if (ascii.group().length() > 1) {
                tokens.add(ascii.group());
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
            for (String word : run.split("")) {
                if (!word.isBlank() && !STOP.contains(word)) {
                    tokens.add(word);
                }
            }
        }
        tokens.removeIf(token -> token.length() == 1 && STOP.contains(token));
        return tokens;
    }

    /**
     * 统计文本的 Token 数。
     *
     * @param text 输入文本
     * @return 去重词元数量
     */
    public static int tokenCount(String text) {
        return tokenize(text).size();
    }

    /**
     * 确定性哈希嵌入：把词元哈希到 256 维向量并做 L2 归一化。
     *
     * @param text 输入文本
     * @return 归一化后的向量
     */
    public static float[] embed(String text) {
        float[] vector = new float[VECTOR_DIM];
        for (String token : tokenize(text)) {
            int hash = token.hashCode();
            // 哈希取模决定维度，正负号由哈希奇偶决定，避免向量同向堆叠
            int index = Math.floorMod(hash, VECTOR_DIM);
            float weight = 1.0f + Math.min(3, token.length() - 1) * 0.25f;
            vector[index] += (hash % 2 == 0 ? weight : -weight);
        }
        double norm = 0;
        for (float value : vector) {
            norm += value * value;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < VECTOR_DIM; i++) {
                vector[i] /= (float) norm;
            }
        }
        return vector;
    }

    /**
     * 余弦相似度：向量已归一化，直接取内积，负值截断为 0。
     *
     * @param a 向量 a
     * @param b 向量 b
     * @return 0~1 的相似度
     */
    public static double cosine(float[] a, float[] b) {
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
    public static void normalize(Map<String, Double> scores) {
        double max = scores.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        if (max > 0) {
            scores.replaceAll((key, value) -> value / max);
        }
    }

    /**
     * 查询词在内容中的覆盖率。
     *
     * @param query   查询词元集合
     * @param content 内容词元集合
     * @return 命中比例（0~1）；查询为空时返回 0
     */
    public static double coverage(Set<String> query, Set<String> content) {
        if (query.isEmpty()) {
            return 0;
        }
        long hit = query.stream().filter(content::contains).count();
        return (double) hit / query.size();
    }

    /**
     * 忽略大小写判断文本是否包含子串。
     *
     * @param text 被查找文本
     * @param part 待查找子串
     * @return 是否包含；part 为空时返回 false
     */
    public static boolean containsIgnoreCase(String text, String part) {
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
    public static List<String> split(String text, int size, int overlap) {
        List<String> parts = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return parts;
        }
        String clean = text.replace("\r", "");
        // 步进 = 窗口大小 - 重叠大小，至少为 1 防止死循环
        int step = Math.max(1, size - overlap);
        for (int i = 0; i < clean.length(); i += step) {
            int end = Math.min(clean.length(), i + size);
            parts.add(clean.substring(i, end));
            if (end >= clean.length()) {
                break;
            }
        }
        return parts;
    }

    /**
     * 保留 4 位小数的四舍五入。
     *
     * @param value 原始值
     * @return 四舍五入后的值
     */
    public static double round(double value) {
        return Math.round(value * 10000d) / 10000d;
    }

    /**
     * BM25 打分（k1=1.2、b=0.75，标准 IDF 公式）。
     *
     * @param chunks  参与打分的切片
     * @param qTokens 查询词元集合
     * @return 切片 ID → BM25 分数
     */
    public static Map<String, Double> bm25(List<com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO> chunks,
                                           Set<String> qTokens) {
        Map<String, Double> scores = new HashMap<>();
        if (qTokens.isEmpty() || chunks.isEmpty()) {
            return scores;
        }
        double totalLength = chunks.stream().mapToInt(c -> tokenize(c.getContent()).size()).sum();
        double averageLength = Math.max(1, totalLength / chunks.size());
        // 文档频率：只统计查询词，降低计算量
        Map<String, Integer> documentFrequency = new HashMap<>();
        List<Set<String>> docTokens = new ArrayList<>();
        for (com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO chunk : chunks) {
            Set<String> tokens = tokenize(chunk.getTitle() + " " + chunk.getContent());
            docTokens.add(tokens);
            for (String token : qTokens) {
                if (tokens.contains(token)) {
                    documentFrequency.merge(token, 1, Integer::sum);
                }
            }
        }
        double k1 = 1.2;
        double b = 0.75;
        for (int i = 0; i < chunks.size(); i++) {
            com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO chunk = chunks.get(i);
            List<String> tokens = new ArrayList<>(tokenize(chunk.getContent()));
            int length = tokens.size();
            double score = 0;
            for (String token : qTokens) {
                int termFrequency = 0;
                for (String current : tokens) {
                    if (current.equals(token)) {
                        termFrequency++;
                    }
                }
                if (termFrequency == 0) {
                    continue;
                }
                int n = chunks.size();
                int dfi = documentFrequency.getOrDefault(token, 0);
                // IDF：出现越少的词权重越高
                double idf = Math.log(1 + (n - dfi + 0.5) / (dfi + 0.5));
                score += idf * termFrequency * (k1 + 1)
                        / (termFrequency + k1 * (1 - b + b * length / averageLength));
            }
            scores.put(chunk.getId(), score);
        }
        return scores;
    }
}
