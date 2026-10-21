package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.KnowledgeNotice;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * AI 知识库数据源映射接口。
 * 只读查询已发布公告，供 RAG ingest 使用。
 */
@Mapper
public interface AiKnowledgeMapper {

    /**
     * 查询全部已发布公告（标题 + 内容）。
     * @return 公告列表
     */
    @Select("SELECT id, title, content FROM mv_notice WHERE status = 'published' ORDER BY id")
    List<KnowledgeNotice> listPublishedNotices();

    /**
     * 按 ID 查询仍处于已发布状态的公告，供单条知识源刷新使用。
     * @param id 公告 ID
     * @return 已发布公告；不存在或已撤回时返回 {@code null}
     */
    @Select("SELECT id, title, content FROM mv_notice WHERE id = #{id} AND status = 'published'")
    KnowledgeNotice publishedNotice(long id);
}
