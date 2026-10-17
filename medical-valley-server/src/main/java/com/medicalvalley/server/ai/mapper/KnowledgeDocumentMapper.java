package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.KnowledgeChunk;
import com.medicalvalley.server.ai.modules.KnowledgeDocument;
import com.medicalvalley.server.ai.modules.KnowledgeDocumentRequest;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

/**
 * 知识文档及检索片段的持久化映射；状态变更由服务层统一触发索引失效。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Mapper
public interface KnowledgeDocumentMapper {
    String COLUMNS = "id, title, category, version, visibility, status, filename, file_size, chunk_count, "
        + "DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt, "
        + "DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updatedAt";

    /**
     * 按创建顺序倒序分页查询文档元数据。
     * @param offset 起始偏移量
     * @param limit 返回条数上限
     * @return 文档列表
     */
    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document ORDER BY id DESC LIMIT #{offset}, #{limit}")
    List<KnowledgeDocument> list(@Param("offset") int offset, @Param("limit") int limit);

    /** @return 文档总数，不受分页条件影响。 */
    @Select("SELECT COUNT(*) FROM mv_knowledge_document")
    long count();

    /**
     * 按主键读取文档元数据。
     * @param id 文档 ID
     * @return 文档不存在时返回 null
     */
    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document WHERE id = #{id}")
    KnowledgeDocument get(long id);

    /** @return 当前所有已发布文档。 */
    @Select("SELECT " + COLUMNS + " FROM mv_knowledge_document WHERE status = 'published' ORDER BY id")
    List<KnowledgeDocument> published();

    /**
     * 插入草稿及原始文件，并将生成的主键写回 values 的 id 项。
     * @param values 文档字段与原始文件内容
     * @return 受影响行数
     */
    @Insert("""
        INSERT INTO mv_knowledge_document
          (title, category, version, visibility, status, filename, file_size, original_file, chunk_count)
        VALUES (#{title}, #{category}, #{version}, #{visibility}, 'draft', #{filename}, #{fileSize}, #{originalFile}, #{chunkCount})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Map<String, Object> values);

    /**
     * 保存一个文档片段。
     * @param documentId 所属文档 ID
     * @param ordinal 文档内顺序，从 1 开始
     * @param location 页码或章节位置
     * @param content 片段正文
     * @return 受影响行数
     */
    @Insert("""
        INSERT INTO mv_knowledge_chunk (document_id, ordinal, location, content)
        VALUES (#{documentId}, #{ordinal}, #{location}, #{content})
        """)
    int insertChunk(@Param("documentId") long documentId, @Param("ordinal") int ordinal,
        @Param("location") String location, @Param("content") String content);

    /**
     * 按片段顺序读取指定文档内容。
     * @param id 文档 ID
     * @return 文档片段列表
     */
    @Select("SELECT id, document_id, ordinal, location, content FROM mv_knowledge_chunk WHERE document_id = #{id} ORDER BY ordinal")
    List<KnowledgeChunk> chunks(long id);

    /**
     * 更新元数据并重置为草稿，避免修改后沿用旧发布状态。
     * @param id 文档 ID
     * @param request 新元数据
     * @return 受影响行数
     */
    @Update("""
        UPDATE mv_knowledge_document SET title = #{request.title}, category = #{request.category},
          version = #{request.version}, visibility = #{request.visibility}, status = 'draft'
        WHERE id = #{id}
        """)
    int update(@Param("id") long id, @Param("request") KnowledgeDocumentRequest request);

    /**
     * 设置文档发布状态。
     * @param id 文档 ID
     * @param status 目标状态
     * @return 受影响行数
     */
    @Update("UPDATE mv_knowledge_document SET status = #{status} WHERE id = #{id}")
    int setStatus(@Param("id") long id, @Param("status") String status);

    /**
     * 发布新版本前停用同标题、同可见范围的其他已发布版本。
     * @param id 当前新版本 ID
     * @param title 标题
     * @param visibility 可见范围
     * @return 被停用的文档数
     */
    @Update("""
        UPDATE mv_knowledge_document SET status = 'disabled'
        WHERE title = #{title} AND visibility = #{visibility} AND status = 'published' AND id <> #{id}
        """)
    int retirePrevious(@Param("id") long id, @Param("title") String title, @Param("visibility") String visibility);

    /** 知识文档原件的二进制内容。 */
    record OriginalFile(byte[] content) {}

    /**
     * 读取文档原件内容。
     * @param id 文档 ID
     * @return 文档不存在时返回 null
     */
    @Select("SELECT original_file AS content FROM mv_knowledge_document WHERE id = #{id}")
    OriginalFile original(long id);

    /**
     * 删除文档；其片段由数据库外键级联清理。
     * @param id 文档 ID
     * @return 受影响行数
     */
    @Delete("DELETE FROM mv_knowledge_document WHERE id = #{id}")
    int delete(long id);
}
