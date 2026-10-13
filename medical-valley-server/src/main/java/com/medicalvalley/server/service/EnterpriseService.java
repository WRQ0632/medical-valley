package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.enterprise.EnterpriseDistributionResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseUpsertRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 企业管理服务
 * 提供企业信息的增删改查功能，包括企业入驻管理
 */
@Service
public class EnterpriseService {

    private final ParkQueryMapper parkQueryMapper;
    private final EnterpriseVerificationService verification;

    public EnterpriseService(ParkQueryMapper parkQueryMapper, EnterpriseVerificationService verification) {
        this.parkQueryMapper = parkQueryMapper;
        this.verification = verification;
    }

    /**
     * 分页查询企业列表
     *
     * @param keyword 搜索关键字（匹配企业名称）
     * @param status 企业状态筛选
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的企业列表
     */
    public PageResponse<EnterpriseItem> listEnterprises(String keyword, String status, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<EnterpriseItem> records = parkQueryMapper.listEnterprises(keyword, status, offset, pageSize);
        long total = parkQueryMapper.countEnterprisesByFilter(keyword, status);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 获取企业分布统计（行业分布、规模分布、状态分布）
     * 列表分页后，企业页图表与统计卡片不再依赖当前页数据，由本方法全量聚合
     *
     * @return 企业分布统计数据
     */
    public EnterpriseDistributionResponse getDistribution() {
        return new EnterpriseDistributionResponse(
            parkQueryMapper.countEnterprisesByIndustry(),
            parkQueryMapper.countEnterprisesByScale(),
            parkQueryMapper.countEnterprisesByStatus()
        );
    }

    /**
     * 根据ID获取企业详情
     *
     * @param id 企业ID
     * @return 企业信息，不存在则返回null
     */
    public EnterpriseItem getEnterprise(long id) {
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 创建新企业
     * 添加新的入驻企业记录
     *
     * @param request 企业信息请求
     * @return 创建后的企业信息
     * @throws IllegalArgumentException 企业名称已存在时抛出
     */
    @Transactional
    public EnterpriseItem createEnterprise(EnterpriseUpsertRequest request) {
        validateEnterpriseName(request.name(), null);
        long id = parkQueryMapper.nextEnterpriseId();
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        parkQueryMapper.insertEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 更新企业信息
     * 企业被置为非 active 状态时，同事务撤销其全部已核验账号的授权（写审计），避免悬空授权
     *
     * @param id 企业ID
     * @param request 新的企业信息
     * @return 更新后的企业信息
     * @throws IllegalArgumentException 企业不存在或名称已存在时抛出
     */
    @Transactional
    public EnterpriseItem updateEnterprise(long id, EnterpriseUpsertRequest request) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        validateEnterpriseName(request.name(), id);
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        if (!"active".equalsIgnoreCase(enterpriseItem.status())) {
            verification.revokeAllForEnterprise(id, "企业「" + enterpriseItem.name() + "」已停用");
        }
        parkQueryMapper.updateEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 删除企业
     * 仅当企业无关联的合同、场地或车位时才能删除；
     * 删除前同事务撤销其全部已核验账号的授权（写审计，审计保留企业 ID 快照）
     *
     * @param id 企业ID
     * @throws IllegalArgumentException 企业不存在或有关联数据时抛出
     */
    @Transactional
    public void deleteEnterprise(long id) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        int contractCount = parkQueryMapper.countContractsByEnterpriseId(id);
        int spaceCount = parkQueryMapper.countSpacesByEnterpriseId(id);
        int parkingCount = parkQueryMapper.countParkingByEnterpriseId(id);
        if (contractCount > 0 || spaceCount > 0 || parkingCount > 0) {
            throw new IllegalArgumentException("该企业存在关联合同、场地或车位数据，不能直接删除");
        }
        verification.revokeAllForEnterprise(id, "企业「" + current.name() + "」已删除");
        parkQueryMapper.deleteEnterprise(id);
    }

    /**
     * 验证企业名称唯一性
     *
     * @param enterpriseName 企业名称
     * @param excludeId 排除的企业ID（用于更新时验证）
     * @throws IllegalArgumentException 名称已存在时抛出
     */
    private void validateEnterpriseName(String enterpriseName, Long excludeId) {
        if (parkQueryMapper.countEnterpriseByName(enterpriseName.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("企业名称已存在");
        }
    }
}
