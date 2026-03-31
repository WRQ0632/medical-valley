package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FeedbackService {

    private final ParkQueryMapper parkQueryMapper;

    public FeedbackService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<FeedbackItem> listFeedbacks(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listFeedbacks(keyword, status, type));
    }

    public FeedbackItem getFeedback(String id) {
        return parkQueryMapper.getFeedback(id);
    }

    @Transactional
    public FeedbackItem createFeedback(FeedbackUpsertRequest request) {
        String id = nextFeedbackId(request.submitTime());
        parkQueryMapper.insertFeedback(
            id, request.userName().trim(), request.type().trim(), request.content().trim(),
            request.submitTime().trim(), request.status().trim(), normalizeProcessTime(request.processTime(), request.status())
        );
        return parkQueryMapper.getFeedback(id);
    }

    @Transactional
    public FeedbackItem updateFeedback(String id, FeedbackUpsertRequest request) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        parkQueryMapper.updateFeedback(
            id, request.userName().trim(), request.type().trim(), request.content().trim(),
            request.submitTime().trim(), request.status().trim(), normalizeProcessTime(request.processTime(), request.status())
        );
        return parkQueryMapper.getFeedback(id);
    }

    @Transactional
    public void deleteFeedback(String id) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        parkQueryMapper.deleteFeedback(id);
    }

    private String nextFeedbackId(String submitTime) {
        String datePart = submitTime.replace("-", "").replace(":", "").replace(" ", "").substring(0, 8);
        return "FB" + datePart + String.format("%04d", parkQueryMapper.nextFeedbackSequence());
    }

    private Integer normalizeProcessTime(Integer processTime, String status) {
        if ("pending".equalsIgnoreCase(status)) {
            return 0;
        }
        return processTime == null ? 0 : processTime;
    }
}
