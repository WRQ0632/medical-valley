package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackTypeProcessTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区反馈查询。
 */
public interface FeedbackQueries {

    /**
     * 分页查询反馈列表。
     * @param keyword 关键词（ID、用户名、内容）
     * @param status 处理状态
     * @param type 反馈类型
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 反馈列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  user_name AS userName,",
        "  feedback_type AS type,",
        "  content,",
        "  DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,",
        "  status,",
        "  process_time AS processTime,",
        "  reply_content AS replyContent",
        "FROM mv_feedback",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (id LIKE CONCAT('%', #{keyword}, '%')",
        "      OR user_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND feedback_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY submit_time DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<FeedbackItem> listFeedbacks(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计反馈数量。
     * @param keyword 关键词（ID、用户名、内容）
     * @param status 处理状态
     * @param type 反馈类型
     * @return 符合条件的反馈数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_feedback",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (id LIKE CONCAT('%', #{keyword}, '%')",
        "      OR user_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND feedback_type = #{type}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countFeedbacksByFilter(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    /**
     * 根据ID获取反馈详情。
     * @param id 反馈ID
     * @return 反馈信息
     */
    @Select("""
        SELECT
          id,
          user_name AS userName,
          feedback_type AS type,
          content,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          process_time AS processTime,
          reply_content AS replyContent
        FROM mv_feedback
        WHERE id = #{id}
        """)
    FeedbackItem getFeedback(@Param("id") String id);

    /**
     * 插入反馈记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_feedback (
          id, user_name, enterprise_id, feedback_type, content, submit_time, status, process_time, reply_content
        ) VALUES (
          #{id}, #{userName}, #{enterpriseId}, #{type}, #{content}, #{submitTime}, #{status}, #{processTime}, #{replyContent}
        )
        """)
    int insertFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("enterpriseId") Long enterpriseId,
        @Param("type") String type,
        @Param("content") String content,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime,
        @Param("replyContent") String replyContent
    );

    /**
     * 更新反馈信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_feedback
        SET user_name = #{userName},
            feedback_type = #{type},
            submit_time = #{submitTime},
            status = #{status},
            process_time = #{processTime},
            reply_content = #{replyContent}
        WHERE id = #{id}
        """)
    int updateFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("type") String type,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime,
        @Param("replyContent") String replyContent
    );

    /**
     * 删除反馈记录。
     * @param id 反馈ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_feedback WHERE id = #{id}")
    int deleteFeedback(@Param("id") String id);

    /**
     * 按反馈类型统计平均处理时长。
     * 仅统计已填写处理时长（process_time > 0）的反馈。
     * @return 各类型平均处理时长列表（单位：小时）
     */
    @Select("""
        SELECT
          feedback_type AS type,
          AVG(process_time) AS avgProcessTime
        FROM mv_feedback
        WHERE process_time IS NOT NULL AND process_time > 0
        GROUP BY feedback_type
        ORDER BY feedback_type
        """)
    List<FeedbackTypeProcessTime> listAvgProcessTimeByType();

    /**
     * 统计全部反馈的平均处理时长。
     * 仅统计已填写处理时长（process_time > 0）的反馈。
     * @return 平均处理时长（小时），无数据时返回 null
     */
    @Select("SELECT AVG(process_time) FROM mv_feedback WHERE process_time IS NOT NULL AND process_time > 0")
    Double avgFeedbackProcessTime();

    @Update("UPDATE mv_feedback SET owner_user_id = #{ownerId} WHERE id = #{id}")
    int setFeedbackOwner(@Param("id") String id, @Param("ownerId") long ownerId);
}
