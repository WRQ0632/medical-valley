package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplyService {

    private final ParkQueryMapper parkQueryMapper;

    public ApplyService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    public PageResponse<ApplyItem> listApplies(String status) {
        return PageResponse.of(parkQueryMapper.listApplies(status));
    }

    public ApplyItem getApply(long id) {
        return parkQueryMapper.getApply(id);
    }

    @Transactional
    public ApplyItem createApply(ApplyUpsertRequest request) {
        long id = parkQueryMapper.nextApplyId();
        String applyNo = "SQ" + request.applyDate().replace("-", "") + String.format("%04d", id);
        parkQueryMapper.insertApply(
            id, applyNo, request.name().trim(), request.contact().trim(),
            request.phone().trim(), request.applyDate().trim(), request.status().trim(), blankToNull(request.reason())
        );
        return parkQueryMapper.getApply(id);
    }

    @Transactional
    public ApplyItem updateApply(long id, ApplyUpsertRequest request) {
        ApplyItem current = parkQueryMapper.getApply(id);
        if (current == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        parkQueryMapper.updateApply(
            id, request.name().trim(), request.contact().trim(),
            request.phone().trim(), request.applyDate().trim(), request.status().trim(), blankToNull(request.reason())
        );
        return parkQueryMapper.getApply(id);
    }

    @Transactional
    public void deleteApply(long id) {
        ApplyItem current = parkQueryMapper.getApply(id);
        if (current == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        parkQueryMapper.deleteApply(id);
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
