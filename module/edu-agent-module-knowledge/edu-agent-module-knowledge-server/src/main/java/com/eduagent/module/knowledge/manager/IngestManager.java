package com.eduagent.module.knowledge.manager;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eduagent.module.knowledge.dal.dataobject.KnowledgeChunkDO;
import com.eduagent.module.knowledge.dal.mapper.KnowledgeChunkMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 文档入库管理器：负责正文切片与切片落库。
 *
 * <p>切片规则与旧版一致：按知识库配置的窗口大小切分，块间保留重叠，页码用片序号近似；
 * 切片 ID 形如 {@code CK-<docId>-<序号>}，保证同一文档重建时引用可追踪。</p>
 */
@Component
public class IngestManager {

    /** 默认切片大小（字符数）。 */
    private static final int DEFAULT_CHUNK_SIZE = 512;

    /** 默认重叠大小（字符数）。 */
    private static final int DEFAULT_OVERLAP = 64;

    /** 知识切片 Mapper。 */
    private final KnowledgeChunkMapper chunkMapper;

    /**
     * 构造函数，注入切片 Mapper。
     *
     * @param chunkMapper 知识切片 Mapper
     */
    public IngestManager(KnowledgeChunkMapper chunkMapper) {
        this.chunkMapper = chunkMapper;
    }

    /**
     * 把文档正文切分为切片实体。
     *
     * @param docId     文档 ID
     * @param kbId      知识库 ID
     * @param kbName    知识库名称
     * @param docName   文档名称
     * @param content   文档正文
     * @param chunkSize 切片大小，为空或非法时使用默认值
     * @param overlap   重叠大小，为空或非法时使用默认值
     * @return 待入库的切片列表
     */
    public List<KnowledgeChunkDO> buildChunks(String docId, String kbId, String kbName, String docName,
                                              String content, Integer chunkSize, Integer overlap) {
        int size = chunkSize == null || chunkSize <= 0 ? DEFAULT_CHUNK_SIZE : chunkSize;
        int gap = overlap == null || overlap < 0 ? DEFAULT_OVERLAP : overlap;
        // 重叠不得大于等于窗口，否则步进为 1 会产生大量重复切片
        if (gap >= size) {
            gap = 0;
        }
        List<String> parts = TextAnalyzer.split(content, size, gap);
        List<KnowledgeChunkDO> chunks = new ArrayList<>(parts.size());
        for (int i = 0; i < parts.size(); i++) {
            KnowledgeChunkDO chunk = new KnowledgeChunkDO();
            chunk.setId("CK-" + docId + "-" + (i + 1));
            chunk.setDocId(docId);
            chunk.setKbId(kbId);
            chunk.setKbName(kbName);
            chunk.setDocName(docName);
            chunk.setChunkIndex(i + 1);
            // 页码用片序号近似，标题带“第 n 段”便于引用定位
            chunk.setPage(i + 1);
            chunk.setTitle(docName + " · 第 " + (i + 1) + " 段");
            chunk.setContent(parts.get(i));
            chunk.setTokens(TextAnalyzer.tokenCount(parts.get(i)));
            chunks.add(chunk);
        }
        return chunks;
    }

    /**
     * 批量写入切片。
     *
     * @param chunks 切片列表
     */
    public void saveChunks(List<KnowledgeChunkDO> chunks) {
        for (KnowledgeChunkDO chunk : chunks) {
            chunkMapper.insert(chunk);
        }
    }

    /**
     * 删除指定文档的全部切片，避免检索到孤儿引用。
     *
     * @param docId 文档 ID
     */
    public void deleteByDocId(String docId) {
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunkDO>().eq(KnowledgeChunkDO::getDocId, docId));
    }
}
