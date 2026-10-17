package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.settlement.ApplyMaterialItem;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 入驻申请补充材料。 */
@Mapper
public interface ApplyMaterialMapper {

    String COLUMNS = "id, apply_id AS applyId, file_name AS fileName, mime_type AS mimeType, "
        + "size_bytes AS sizeBytes, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt";

    /**
     * 保存正式入驻申请的材料内容。
     * @param values 申请 ID、所有者和文件字段
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_apply_material (apply_id, owner_user_id, file_name, mime_type, size_bytes, content)
        VALUES (#{applyId}, #{ownerUserId}, #{fileName}, #{mimeType}, #{sizeBytes}, #{content})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Map<String, Object> values);

    /**
     * 查询指定申请的材料元数据。
     * @param applyId 正式申请 ID
     * @return 按材料 ID 排序的材料列表
     */
    @Select("SELECT " + COLUMNS + " FROM mv_apply_material WHERE apply_id = #{applyId} ORDER BY id")
    List<ApplyMaterialItem> listByApplyId(@Param("applyId") long applyId);

    /**
     * 按材料 ID 查询材料元数据。
     * @param id 材料 ID
     * @return 材料；不存在时返回 {@code null}
     */
    @Select("SELECT " + COLUMNS + " FROM mv_apply_material WHERE id = #{id}")
    ApplyMaterialItem findById(@Param("id") long id);

    /**
     * 锁定读取指定申请的现有材料 ID。
     * 使用当前读，避免事务较早建立的一致性快照漏掉已提交的并发上传。
     * @param applyId 正式申请 ID
     * @return 当前材料 ID；上传上限为 5，因此结果集有界
     */
    @Select("SELECT id FROM mv_apply_material WHERE apply_id = #{applyId} ORDER BY id LIMIT 5 FOR UPDATE")
    List<Long> lockIdsByApplyId(@Param("applyId") long applyId);

    /** 下载材料所需的文件正文。 */
    record MaterialContent(byte[] content) {}

    /**
     * 按材料 ID 读取文件正文。
     * @param id 材料 ID
     * @return 文件内容；材料不存在时返回 {@code null}
     */
    @Select("SELECT content FROM mv_apply_material WHERE id = #{id}")
    MaterialContent content(@Param("id") long id);
}
