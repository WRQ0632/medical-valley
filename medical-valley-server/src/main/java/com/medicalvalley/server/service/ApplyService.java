package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyEnterpriseProfile;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import java.time.LocalDate;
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
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的申请列表
     */
    public PageResponse<ApplyItem> listApplies(String status, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<ApplyItem> records = parkQueryMapper.listApplies(status, offset, pageSize);
        long total = parkQueryMapper.countAppliesByFilter(status);
        return PageResponse.of(records, total, page, pageSize);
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
        Long enterpriseId = parkQueryMapper.findEnterpriseIdByName(request.name().trim());
        parkQueryMapper.insertApply(
            id, applyNo, request.name().trim(), enterpriseId, request.contact().trim(),
            request.phone().trim(), blankToNull(request.industry()), blankToNull(request.scale()),
            blankToNull(request.address()), blankToNull(request.description()),
            request.applyDate().trim(), request.status().trim(), blankToNull(request.reason())
        );
        return parkQueryMapper.getApply(id);
    }

    /**
     * 更新入驻申请
     * 状态变为 approved 时触发企业建档挂接：若 mv_enterprise 中不存在该企业则自动创建，
     * 并回写 apply.enterprise_id 与 enterprise_user.enterprise_id（企业改名不再导致数据断联）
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
        if ("approved".equalsIgnoreCase(request.status().trim())) {
            linkEnterpriseOnApproval(id, request);
        }
        return parkQueryMapper.getApply(id);
    }

    /**
     * 审批通过后的企业建档与关联回写。
     * 按企业名称查找 mv_enterprise，不存在则以申请单字段自动建档；
     * 随后回写申请单与提交该申请的企业用户的 enterprise_id，并激活企业用户账号。
     */
    private void linkEnterpriseOnApproval(long applyId, ApplyUpsertRequest request) {
        String enterpriseName = request.name().trim();
        Long enterpriseId = parkQueryMapper.findEnterpriseIdByName(enterpriseName);
        if (enterpriseId == null) {
            enterpriseId = createEnterpriseFromApply(applyId, request);
        }
        parkQueryMapper.updateApplyEnterpriseId(applyId, enterpriseId);
        parkQueryMapper.linkEnterpriseUserOnApproval(applyId, enterpriseId);
    }

    /**
     * 以申请单字段自动创建企业档案。
     * 申请单未填写行业/规模时按默认值建档，管理端可后续补全。
     */
    private long createEnterpriseFromApply(long applyId, ApplyUpsertRequest request) {
        ApplyEnterpriseProfile profile = parkQueryMapper.getApplyEnterpriseProfile(applyId);
        String industry = profile != null ? blankToNull(profile.industry()) : null;
        String scale = profile != null ? blankToNull(profile.scale()) : null;
        long enterpriseId = parkQueryMapper.nextEnterpriseId();
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            enterpriseId,
            request.name().trim(),
            industry != null ? industry : "其他",
            scale != null ? scale : "50人以下",
            scaleValueOf(scale),
            request.contact().trim(),
            request.phone().trim(),
            "active",
            request.applyDate().trim().isEmpty() ? LocalDate.now().toString() : request.applyDate().trim()
        );
        parkQueryMapper.insertEnterprise(enterpriseItem);
        return enterpriseId;
    }

    /**
     * 规模标签对应的规模级别（与企业端表单选项保持一致）。
     */
    private int scaleValueOf(String scale) {
        if (scale == null) {
            return 1;
        }
        return switch (scale) {
            case "50-200人" -> 2;
            case "200-500人" -> 3;
            case "500人以上" -> 4;
            default -> 1;
        };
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
