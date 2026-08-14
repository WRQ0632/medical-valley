package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.ModelConfigRow;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * AI 模型配置持久化映射接口。
 * 配置存于 mv_model_config 表，允许多行，enabled=1 唯一生效（由 ModelConfigService 保证）。
 */
@Mapper
public interface AiModelConfigMapper {

    String COLUMNS = """
        id, name, base_url, api_key, chat_model, embedding_model, enabled,
        DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt,
        DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updatedAt
        """;

    /**
     * 查询全部模型配置。
     * @return 配置列表
     */
    @Select("SELECT " + COLUMNS + " FROM mv_model_config ORDER BY id")
    List<ModelConfigRow> listAll();

    /**
     * 按ID查询模型配置。
     * @param id 配置ID
     * @return 配置行；不存在返回 null
     */
    @Select("SELECT " + COLUMNS + " FROM mv_model_config WHERE id = #{id}")
    ModelConfigRow findById(@Param("id") long id);

    /**
     * 查询当前启用的模型配置。
     * @return 启用的配置行；无启用配置返回 null
     */
    @Select("SELECT " + COLUMNS + " FROM mv_model_config WHERE enabled = 1 ORDER BY id LIMIT 1")
    ModelConfigRow findEnabled();

    /**
     * 新增模型配置。
     * @return 影响行数
     */
    @Insert("""
        INSERT INTO mv_model_config (name, base_url, api_key, chat_model, embedding_model, enabled)
        VALUES (#{name}, #{baseUrl}, #{apiKey}, #{chatModel}, #{embeddingModel}, #{enabled})
        """)
    int insert(
        @Param("name") String name,
        @Param("baseUrl") String baseUrl,
        @Param("apiKey") String apiKey,
        @Param("chatModel") String chatModel,
        @Param("embeddingModel") String embeddingModel,
        @Param("enabled") boolean enabled
    );

    /**
     * 获取当前连接最后一次插入的自增ID（需在 insert 后、同一事务内调用）。
     * @return 自增ID
     */
    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    /**
     * 更新模型配置。
     * @param row 配置行
     * @return 影响行数
     */
    @Update("""
        UPDATE mv_model_config
        SET name = #{name},
            base_url = #{baseUrl},
            api_key = #{apiKey},
            chat_model = #{chatModel},
            embedding_model = #{embeddingModel},
            enabled = #{enabled}
        WHERE id = #{id}
        """)
    int update(ModelConfigRow row);

    /**
     * 删除模型配置。
     * @param id 配置ID
     * @return 影响行数
     */
    @Delete("DELETE FROM mv_model_config WHERE id = #{id}")
    int delete(@Param("id") long id);

    /**
     * 禁用全部配置（启用切换前调用）。
     * @return 影响行数
     */
    @Update("UPDATE mv_model_config SET enabled = 0 WHERE enabled = 1")
    int disableAll();

    /**
     * 设置指定配置的启用状态。
     * @param id 配置ID
     * @param enabled 是否启用
     * @return 影响行数
     */
    @Update("UPDATE mv_model_config SET enabled = #{enabled} WHERE id = #{id}")
    int updateEnabled(@Param("id") long id, @Param("enabled") boolean enabled);
}
