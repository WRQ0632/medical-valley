package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackProcessTimeStatsResponse;
import com.medicalvalley.server.modules.feedback.FeedbackUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 反馈管理服务
 * 提供用户意见反馈的增删改查功能，支持按类型、状态筛选
 */
@Service
public class FeedbackService {

    private final ParkQueryMapper parkQueryMapper;

    public FeedbackService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 分页查询反馈列表
     *
     * @param keyword 搜索关键字
     * @param status 反馈状态筛选（pending/processed等）
     * @param type 反馈类型筛选
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的反馈列表
     */
    public PageResponse<FeedbackItem> listFeedbacks(String keyword, String status, String type, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<FeedbackItem> records = parkQueryMapper.listFeedbacks(keyword, status, type, offset, pageSize);
        long total = parkQueryMapper.countFeedbacksByFilter(keyword, status, type);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取反馈详情
     *
     * @param id 反馈ID
     * @return 反馈信息，不存在则返回null
     */
    public FeedbackItem getFeedback(String id) {
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 创建新的反馈记录
     * 自动生成反馈编号，格式为：FB + 日期 + 序号
     *
     * @param request 反馈信息请求
     * @return 创建后的反馈记录
     */
    @Transactional
    public FeedbackItem createFeedback(FeedbackUpsertRequest request) {
        String id = nextFeedbackId(request.submitTime());
        String status = request.status().trim();
        String replyContent = normalizeReplyContent(request.replyContent());
        requireReplyForRepliedStatus(status, replyContent, false);
        parkQueryMapper.insertFeedback(
            id, request.userName().trim(), request.enterpriseId(), request.type().trim(), request.content().trim(),
            request.submitTime().trim(), status, normalizeProcessTime(request.processTime(), status), replyContent
        );
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 更新反馈记录
     *
     * @param id 反馈ID
     * @param request 新的反馈信息
     * @return 更新后的反馈记录
     * @throws IllegalArgumentException 反馈记录不存在时抛出
     */
    @Transactional
    public FeedbackItem updateFeedback(String id, FeedbackUpsertRequest request) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        String status = request.status().trim();
        String replyContent = normalizeReplyContent(request.replyContent());
        if (replyContent == null) {
            replyContent = current.replyContent();
        }
        requireReplyForRepliedStatus(status, replyContent, "replied".equalsIgnoreCase(current.status()));
        parkQueryMapper.updateFeedback(
            id, request.userName().trim(), request.type().trim(), request.submitTime().trim(), status,
            normalizeProcessTime(request.processTime(), status), replyContent
        );
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 删除反馈记录
     *
     * @param id 反馈ID
     * @throws IllegalArgumentException 反馈记录不存在时抛出
     */
    @Transactional
    public void deleteFeedback(String id) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        parkQueryMapper.deleteFeedback(id);
    }

    /**
     * 获取反馈处理时效统计
     * 包含全部反馈的平均处理时长及按类型分组的平均处理时长
     *
     * @return 反馈处理时效统计数据（单位：小时）
     */
    public FeedbackProcessTimeStatsResponse getProcessTimeStats() {
        Double average = parkQueryMapper.avgFeedbackProcessTime();
        return new FeedbackProcessTimeStatsResponse(
            average == null ? 0 : average,
            parkQueryMapper.listAvgProcessTimeByType()
        );
    }

    /**
     * 生成反馈ID
     * 格式为：FB + 日期时间（前8位）+ 4位序号
     */
    private String nextFeedbackId(String submitTime) {
        String datePart = submitTime.replace("-", "").replace(":", "").replace(" ", "").substring(0, 8);
        return "FB" + datePart + String.format("%04d", parkQueryMapper.nextFeedbackSequence());
    }

    /**
     * 规范化处理时长
     * 待处理状态时返回0
     */
    private Integer normalizeProcessTime(Integer processTime, String status) {
        if ("pending".equalsIgnoreCase(status)) {
            return 0;
        }
        return processTime == null ? 0 : processTime;
    }

    private String normalizeReplyContent(String replyContent) {
        if (replyContent == null || replyContent.isBlank()) {
            return null;
        }
        return replyContent.trim();
    }

    private void requireReplyForRepliedStatus(String status, String replyContent, boolean alreadyReplied) {
        if ("replied".equalsIgnoreCase(status) && replyContent == null && !alreadyReplied) {
            throw new IllegalArgumentException("标记为已回复时必须填写回复内容");
        }
    }
}
