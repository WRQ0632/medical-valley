package com.medicalvalley.server.mapper;

import java.util.List;
import java.util.Map;
import com.medicalvalley.server.modules.settlement.ApplyTaskItem.Material;
import org.apache.ibatis.annotations.*;

/**
 * 持久化企业端入驻办理任务及其暂存材料。
 * 查询和写入均按任务所有者约束；需要跨写操作保持一致时由服务层先锁定账号与任务。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Mapper
public interface ApplyTaskMapper {
    /** 办理任务的持久化字段。 */
    record Row(String id, long ownerUserId, String status, int revision, String payload,
               Long applyId, String applyNo) {}
    String COLS = "id, owner_user_id AS ownerUserId, status, revision, payload, apply_id AS applyId, apply_no AS applyNo";
    /**
     * 查询用户最近创建的任务，不加锁。
     * @param owner 任务所有者用户 ID
     * @return 最近任务；不存在时返回 {@code null}
     */
    @Select("SELECT " + COLS + " FROM mv_apply_task WHERE owner_user_id=#{owner} ORDER BY created_at DESC, id DESC LIMIT 1")
    Row latest(long owner);
    /**
     * 在当前事务中锁定用户最近创建的任务。
     * @param owner 任务所有者用户 ID
     * @return 最近任务；不存在时返回 {@code null}
     */
    @Select("SELECT " + COLS + " FROM mv_apply_task WHERE owner_user_id=#{owner} ORDER BY created_at DESC, id DESC LIMIT 1 FOR UPDATE")
    Row latestForUpdate(long owner);
    /**
     * 按任务 ID 和所有者查询任务，避免跨账号读取。
     * @param id 任务 ID
     * @param owner 任务所有者用户 ID
     * @return 匹配的任务；无权访问或不存在时返回 {@code null}
     */
    @Select("SELECT " + COLS + " FROM mv_apply_task WHERE id=#{id} AND owner_user_id=#{owner}")
    Row find(@Param("id") String id, @Param("owner") long owner);
    /**
     * 在当前事务中锁定本人任务。
     * @param id 任务 ID
     * @param owner 任务所有者用户 ID
     * @return 匹配的任务；无权访问或不存在时返回 {@code null}
     */
    @Select("SELECT " + COLS + " FROM mv_apply_task WHERE id=#{id} AND owner_user_id=#{owner} FOR UPDATE")
    Row lock(@Param("id") String id, @Param("owner") long owner);
    /**
     * 插入新的编辑中草稿。
     * @param id 任务 ID
     * @param owner 任务所有者用户 ID
     * @param payload 序列化后的申请信息
     */
    @Insert("INSERT INTO mv_apply_task(id,owner_user_id,status,revision,payload) VALUES(#{id},#{owner},'editing',0,#{payload})")
    void insert(@Param("id") String id, @Param("owner") long owner, @Param("payload") String payload);
    /**
     * 更新草稿内容并递增版本号。
     * @param id 任务 ID
     * @param payload 序列化后的申请信息
     */
    @Update("UPDATE mv_apply_task SET payload=#{payload},revision=revision+1 WHERE id=#{id}")
    void save(@Param("id") String id, @Param("payload") String payload);
    /**
     * 将任务标记为已提交并关联正式申请。
     * @param id 任务 ID
     * @param applyId 正式申请 ID
     * @param applyNo 正式申请编号
     */
    @Update("UPDATE mv_apply_task SET status='submitted',apply_id=#{applyId},apply_no=#{applyNo},revision=revision+1 WHERE id=#{id}")
    void submitted(@Param("id") String id, @Param("applyId") long applyId, @Param("applyNo") String applyNo);
    /**
     * 查询任务材料列表，不返回文件正文。
     * @param id 任务 ID
     * @return 材料元数据
     */
    @Select("SELECT id,file_name AS fileName,mime_type AS mimeType,size_bytes AS sizeBytes,category,recognition_status AS recognitionStatus,suggested_enterprise_name AS suggestedEnterpriseName FROM mv_apply_task_material WHERE task_id=#{id} ORDER BY id")
    List<Material> materials(String id);
    /**
     * 在当前事务中锁定任务材料，用于校验数量和串行化变更。
     * @param id 任务 ID
     * @return 已锁定的材料元数据
     */
    @Select("SELECT id,file_name AS fileName,mime_type AS mimeType,size_bytes AS sizeBytes,category,recognition_status AS recognitionStatus,suggested_enterprise_name AS suggestedEnterpriseName FROM mv_apply_task_material WHERE task_id=#{id} ORDER BY id FOR UPDATE")
    List<Material> lockMaterials(String id);
    /**
     * 保存已校验的材料及其识别结果。
     * @param values 材料字段和值
     */
    @Insert("INSERT INTO mv_apply_task_material(task_id,file_name,mime_type,size_bytes,content,category,recognition_status,suggested_enterprise_name) VALUES(#{taskId},#{fileName},#{mimeType},#{sizeBytes},#{content},#{category},#{recognitionStatus},#{suggestedEnterpriseName})")
    void insertMaterial(Map<String,Object> values);
    /** 材料下载所需的文件内容。 */
    record Content(String fileName, String mimeType, byte[] content) {}
    /**
     * 读取本人任务中的指定材料正文。
     * @param id 任务 ID
     * @param materialId 材料 ID
     * @return 文件名、媒体类型和正文；材料不存在时返回 {@code null}
     */
    @Select("SELECT file_name AS fileName,mime_type AS mimeType,content FROM mv_apply_task_material WHERE task_id=#{id} AND id=#{materialId}")
    Content content(@Param("id") String id,@Param("materialId") long materialId);
    /**
     * 删除任务中的一项材料。
     * @param id 任务 ID
     * @param materialId 材料 ID
     */
    @Delete("DELETE FROM mv_apply_task_material WHERE id=#{materialId} AND task_id=#{id}")
    void deleteMaterial(@Param("id") String id, @Param("materialId") long materialId);
    /**
     * 删除任务的全部暂存材料。
     * @param id 任务 ID
     */
    @Delete("DELETE FROM mv_apply_task_material WHERE task_id=#{id}")
    void deleteMaterials(String id);
    /**
     * 仅删除指定所有者的编辑中草稿。
     * @param id 任务 ID
     * @param owner 任务所有者用户 ID
     */
    @Delete("DELETE FROM mv_apply_task WHERE id=#{id} AND owner_user_id=#{owner} AND status='editing'")
    void deleteDraft(@Param("id") String id, @Param("owner") long owner);
    /**
     * 递增任务版本号，标记关联材料已发生变化。
     * @param id 任务 ID
     */
    @Update("UPDATE mv_apply_task SET revision=revision+1 WHERE id=#{id}")
    void touch(String id);
    /**
     * 将任务材料复制到正式申请材料表，并绑定所有者。
     * @param id 任务 ID
     * @param applyId 正式申请 ID
     * @param owner 任务所有者用户 ID
     */
    @Insert("INSERT INTO mv_apply_material(apply_id,owner_user_id,file_name,mime_type,size_bytes,content) SELECT #{applyId},#{owner},file_name,mime_type,size_bytes,content FROM mv_apply_task_material WHERE task_id=#{id}")
    void attach(@Param("id") String id, @Param("applyId") long applyId, @Param("owner") long owner);
}
