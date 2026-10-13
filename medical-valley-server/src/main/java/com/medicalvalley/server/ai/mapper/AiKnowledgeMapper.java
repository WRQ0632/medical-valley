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

    @Select("SELECT id, title, content FROM mv_notice WHERE id = #{id} AND status = 'published'")
    KnowledgeNotice publishedNotice(long id);
}
