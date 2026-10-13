package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.KnowledgeChunk;
import com.medicalvalley.server.ai.modules.KnowledgeDocument;
import com.medicalvalley.server.ai.modules.KnowledgeDocumentRequest;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface KnowledgeDocumentMapper {
    String COLUMNS = "id, title, category, version, visibility, status, filename, file_size, chunk_count, "
        + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt, "
        + "DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updatedAt";

    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<KnowledgeDocument> list(@Param("offset") int offset, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM mv_knowledge_document")
    long count();

    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document WHERE id = #{id}")
    KnowledgeDocument get(long id);

    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document WHERE status = 'published' ORDER BY id")
    List<KnowledgeDocument> published();

    @Insert("""
        INSERT INTO mv_knowledge_document
          (title, category, version, visibility, status, filename, file_size, original_file, chunk_count)
        VALUES (#{title}, #{category}, #{version}, #{visibility}, 'draft', #{filename}, #{fileSize}, #{originalFile}, #{chunkCount})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Map<String, Object> values);

    @Insert("""
        INSERT INTO mv_knowledge_chunk (document_id, ordinal, location, content)
        VALUES (#{documentId}, #{ordinal}, #{location}, #{content})
        """)
    int insertChunk(@Param("documentId") long documentId, @Param("ordinal") int ordinal,
        @Param("location") String location, @Param("content") String content);

    @Select("SELECT id, document_id, ordinal, location, content FROM mv_knowledge_chunk WHERE document_id = #{id} ORDER BY ordinal")
    List<KnowledgeChunk> chunks(long id);

    @Update("""
        UPDATE mv_knowledge_document SET title = #{request.title}, category = #{request.category},
          version = #{request.version}, visibility = #{request.visibility}, status = 'draft'
        WHERE id = #{id}
        """)
    int update(@Param("id") long id, @Param("request") KnowledgeDocumentRequest request);

    @Update("UPDATE mv_knowledge_document SET status = #{status} WHERE id = #{id}")
    int setStatus(@Param("id") long id, @Param("status") String status);

    @Update("""
        UPDATE mv_knowledge_document SET status = 'disabled'
        WHERE title = #{title} AND visibility = #{visibility} AND status = 'published' AND id <> #{id}
        """)
    int retirePrevious(@Param("id") long id, @Param("title") String title, @Param("visibility") String visibility);

    record OriginalFile(byte[] content) {}

    @Select("SELECT original_file AS content FROM mv_knowledge_document WHERE id = #{id}")
    OriginalFile original(long id);

    @Delete("DELETE FROM mv_knowledge_document WHERE id = #{id}")
    int delete(long id);
}
