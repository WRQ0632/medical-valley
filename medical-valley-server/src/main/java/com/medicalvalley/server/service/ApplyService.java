package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 入驻申请服务
 * 提供企业入驻申请的增删改查功能
 */
@Service
public class ApplyService {

    private final ParkQueryMapper parkQueryMapper;

    public ApplyService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 分页查询入驻申请列表
     *
     * @param status 申请状态筛选（pending/approved/rejected等）
     * @return 分页后的申请列表
     */
    public PageResponse<ApplyItem> listApplies(String status) {
        return PageResponse.of(parkQueryMapper.listApplies(status));
    }

    /**
     * 根据ID获取申请详情
     *
     * @param id 申请ID
     * @return 申请信息，不存在则返回null
     */
    public ApplyItem getApply(long id) {
        return parkQueryMapper.getApply(id);
    }

    /**
     * 创建新的入驻申请
     * 自动生成申请编号，格式为：SQ + 日期 + 序号
     *
     * @param request 申请信息请求
     * @return 创建后的申请信息
     */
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

    /**
     * 更新入驻申请
     *
     * @param id 申请ID
     * @param request 新的申请信息
     * @return 更新后的申请信息
     * @throws IllegalArgumentException 申请不存在时抛出
     */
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

    /**
     * 删除入驻申请
     *
     * @param id 申请ID
     * @throws IllegalArgumentException 申请不存在时抛出
     */
    @Transactional
    public void deleteApply(long id) {
        ApplyItem current = parkQueryMapper.getApply(id);
        if (current == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        parkQueryMapper.deleteApply(id);
    }

    /**
     * 将空白字符串转换为null
     */
    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
