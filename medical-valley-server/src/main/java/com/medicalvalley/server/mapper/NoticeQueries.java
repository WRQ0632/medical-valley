package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.notice.NoticeItem;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区公告查询。
 */
public interface NoticeQueries {

    /**
     * 插入公告记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_notice (
          id, title, notice_type, content, status, publish_time, publish_date, publisher, views
        ) VALUES (
          #{id}, #{title}, #{type}, #{content}, #{status}, #{publishTime}, #{publishDate}, #{publisher}, #{views}
        )
        """)
    int insertNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    /**
     * 更新公告信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_notice
        SET title = #{title},
            notice_type = #{type},
            content = #{content},
            status = #{status},
            publish_time = #{publishTime},
            publish_date = #{publishDate},
            publisher = #{publisher},
            views = #{views}
        WHERE id = #{id}
        """)
    int updateNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    /**
     * 删除公告记录。
     * @param id 公告ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_notice WHERE id = #{id}")
    int deleteNotice(@Param("id") long id);

    /**
     * 分页查询公告列表。
     * status 为空时仅返回已发布公告（供通知铃铛等默认视图）；
     * status 为 all 时不过滤（管理端可见草稿/已下线）；其余值精确过滤。
     * @param range 时间范围筛选（week-本周、month-本月、older-更早）
     * @param keyword 关键词（标题、内容）
     * @param status 状态筛选（空-仅已发布、all-全部、其余-精确匹配）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 公告列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  title,",
        "  notice_type AS type,",
        "  content,",
        "  status,",
        "  DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,",
        "  DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,",
        "  publisher,",
        "  views",
        "FROM mv_notice",
        "<where>",
        "  <if test='status == null or status == \"\"'>",
        "    AND status = 'published'",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='keyword != null and keyword != &quot;&quot;'>",
        "    AND (LOCATE(#{keyword}, title) &gt; 0 OR LOCATE(#{keyword}, content) &gt; 0)",
        "  </if>",
        "  <if test='range == \"week\"'>",
        "    AND publish_date &gt;= DATE_SUB(CURDATE(), INTERVAL 7 DAY)",
        "  </if>",
        "  <if test='range == \"month\"'>",
        "    AND publish_date &gt;= DATE_FORMAT(CURDATE(), '%Y-%m-01')",
        "  </if>",
        "  <if test='range == \"older\"'>",
        "    AND publish_date &lt; DATE_SUB(CURDATE(), INTERVAL 1 MONTH)",
        "  </if>",
        "</where>",
        "ORDER BY publish_date DESC, id DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<NoticeItem> listNotices(@Param("range") String range, @Param("keyword") String keyword,
                                 @Param("status") String status,
                                 @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计公告数量。
     * status 语义同 listNotices：空-仅已发布，all-全部，其余-精确匹配。
     * @param range 时间范围筛选（week-本周、month-本月、older-更早）
     * @param keyword 关键词（标题、内容）
     * @param status 状态筛选
     * @return 符合条件的公告数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_notice",
        "<where>",
        "  <if test='status == null or status == \"\"'>",
        "    AND status = 'published'",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='keyword != null and keyword != &quot;&quot;'>",
        "    AND (LOCATE(#{keyword}, title) &gt; 0 OR LOCATE(#{keyword}, content) &gt; 0)",
        "  </if>",
        "  <if test='range == \"week\"'>",
        "    AND publish_date &gt;= DATE_SUB(CURDATE(), INTERVAL 7 DAY)",
        "  </if>",
        "  <if test='range == \"month\"'>",
        "    AND publish_date &gt;= DATE_FORMAT(CURDATE(), '%Y-%m-01')",
        "  </if>",
        "  <if test='range == \"older\"'>",
        "    AND publish_date &lt; DATE_SUB(CURDATE(), INTERVAL 1 MONTH)",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countNoticesByFilter(@Param("range") String range, @Param("keyword") String keyword,
                              @Param("status") String status);

    /**
     * 根据ID获取公告详情。
     * @param id 公告ID
     * @return 公告信息
     */
    @Select("""
        SELECT
          id,
          title,
          notice_type AS type,
          content,
          status,
          DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,
          DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,
          publisher,
          views
        FROM mv_notice
        WHERE id = #{id}
        """)
    NoticeItem getNotice(@Param("id") long id);
}
