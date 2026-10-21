package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.notice.NoticeInboxItem;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 园区公告收件箱已读状态。 */
@Mapper
public interface NoticeReadMapper {

    /**
     * 查询已发布公告收件箱，并按用户标记是否已读。
     * @param userId 当前登录用户 ID
     * @param recentOnly 是否仅查询近七天公告
     * @param limit 最大返回条数
     * @return 按发布时间倒序排列的公告
     */
    @Select({
        "<script>",
        "SELECT n.id, n.title, n.notice_type AS type, n.content,",
        "DATE_FORMAT(n.publish_time, '%Y-%m-%d %H:%i:%s') AS publishTime,",
        "(r.notice_id IS NOT NULL) AS hasRead",
        "FROM mv_notice n",
        "LEFT JOIN mv_notice_read_state r ON r.notice_id = n.id AND r.user_id = #{userId}",
        "WHERE n.status = 'published'",
        "<if test='recentOnly'>AND n.publish_date >= DATE_SUB(CURDATE(), INTERVAL 7 DAY)</if>",
        "ORDER BY n.publish_time DESC, n.id DESC",
        "LIMIT #{limit}",
        "</script>"
    })
    List<NoticeInboxItem> listInbox(@Param("userId") long userId, @Param("recentOnly") boolean recentOnly,
                                    @Param("limit") int limit);

    /** 为当前用户将所有已发布公告标记为已读；唯一键使重复请求安全。 */
    @Insert("""
        INSERT IGNORE INTO mv_notice_read_state (user_id, notice_id, read_at)
        SELECT #{userId}, id, CURRENT_TIMESTAMP
        FROM mv_notice
        WHERE status = 'published'
        """)
    int markAllPublishedRead(@Param("userId") long userId);
}
