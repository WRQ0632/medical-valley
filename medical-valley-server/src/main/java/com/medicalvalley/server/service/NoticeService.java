package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.notice.NoticeUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 公告管理服务
 * 提供系统公告的增删改查功能，支持按范围筛选
 */
@Service
public class NoticeService {

    private final ParkQueryMapper parkQueryMapper;
    private final com.medicalvalley.server.ai.service.KnowledgeService knowledgeService;

    public NoticeService(ParkQueryMapper parkQueryMapper, com.medicalvalley.server.ai.service.KnowledgeService knowledgeService) {
        this.parkQueryMapper = parkQueryMapper;
        this.knowledgeService = knowledgeService;
    }

    /**
     * 分页查询公告列表
     *
     * @param range 公告范围筛选（如：全部、企业端、管理端等）
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的公告列表
     */
    public PageResponse<NoticeItem> listNotices(String range, int page, int pageSize) {
        return listNotices(range, null, null, page, pageSize);
    }

    /**
     * 分页查询公告列表
     *
     * @param range 时间范围筛选（week-本周、month-本月、older-更早）
     * @param keyword 关键词（标题、内容）
     * @param status 状态筛选（null-仅已发布、all-全部、其余-精确匹配）
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的公告列表
     */
    public PageResponse<NoticeItem> listNotices(String range, String keyword, String status, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<NoticeItem> records = parkQueryMapper.listNotices(range, keyword, status, offset, pageSize);
        long total = parkQueryMapper.countNoticesByFilter(range, keyword, status);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取公告详情
     *
     * @param id 公告ID
     * @return 公告信息，不存在则返回null
     */
    public NoticeItem getNotice(long id) {
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 创建新公告
     *
     * @param request 公告信息请求
     * @return 创建后的公告信息
     */
    @Transactional
    public NoticeItem createNotice(NoticeUpsertRequest request) {
        long id = parkQueryMapper.nextNoticeId();
        parkQueryMapper.insertNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        knowledgeService.invalidateAfterCommit();
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 更新公告
     *
     * @param id 公告ID
     * @param request 新的公告信息
     * @return 更新后的公告信息
     * @throws IllegalArgumentException 公告不存在时抛出
     */
    @Transactional
    public NoticeItem updateNotice(long id, NoticeUpsertRequest request) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.updateNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        knowledgeService.invalidateAfterCommit();
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 删除公告
     *
     * @param id 公告ID
     * @throws IllegalArgumentException 公告不存在时抛出
     */
    @Transactional
    public void deleteNotice(long id) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.deleteNotice(id);
        knowledgeService.invalidateAfterCommit();
    }

    /**
     * 规范化公告发布时间
     * 将日期补全为日期 + 09:00 格式
     */
    private String normalizeNoticePublishTime(String publishDate) {
        return publishDate.trim() + " 09:00";
    }
}
