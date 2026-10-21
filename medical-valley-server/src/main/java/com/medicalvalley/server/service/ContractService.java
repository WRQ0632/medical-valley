package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.contract.ContractAmountTrendResponse;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractMonthlyAmount;
import com.medicalvalley.server.modules.contract.ContractUpsertRequest;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 合同管理服务
 * 提供企业合同的增删改查功能，支持按编号、状态、类型筛选
 */
@Service
public class ContractService {

    private final ParkQueryMapper parkQueryMapper;

    public ContractService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 分页查询合同列表
     *
     * @param keyword 搜索关键字（匹配合同编号、企业名称）
     * @param status 合同状态筛选
     * @param type 合同类型筛选
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的合同列表
     */
    public PageResponse<ContractItem> listContracts(String keyword, String status, String type, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<ContractItem> records = parkQueryMapper.listContracts(keyword, status, type, offset, pageSize);
        long total = parkQueryMapper.countContractsByFilter(keyword, status, type);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取合同详情
     *
     * @param id 合同ID
     * @return 合同信息，不存在则返回null
     */
    public ContractItem getContract(long id) {
        return parkQueryMapper.getContract(id);
    }

    /**
     * 创建新合同
     *
     * @param request 合同信息请求
     * @return 创建后的合同信息
     * @throws IllegalArgumentException 合同编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public ContractItem createContract(ContractUpsertRequest request) {
        validateDates(request);
        validateContractNo(request.contractNo(), null);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        long id = parkQueryMapper.nextContractId();
        parkQueryMapper.insertContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    /**
     * 更新合同信息
     *
     * @param id 合同ID
     * @param request 新的合同信息
     * @return 更新后的合同信息
     * @throws IllegalArgumentException 合同不存在、编号已存在或关联企业不存在时抛出
     */
    @Transactional
    public ContractItem updateContract(long id, ContractUpsertRequest request) {
        validateDates(request);
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        validateContractNo(request.contractNo(), id);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        parkQueryMapper.updateContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    /**
     * 删除合同
     *
     * @param id 合同ID
     * @throws IllegalArgumentException 合同不存在时抛出
     */
    @Transactional
    public void deleteContract(long id) {
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        parkQueryMapper.deleteContract(id);
    }

    /**
     * 查询未来指定天数内即将到期的合同（合同到期预警）。
     *
     * @param days 未来天数（由调用方收敛边界）
     * @param limit 最大返回条数
     * @return 即将到期合同分页（单页，total 为范围内总数）
     */
    public PageResponse<ContractItem> listExpiringContracts(int days, int limit) {
        PageBounds.check(1, limit);
        List<ContractItem> records = parkQueryMapper.listExpiringContracts(days, limit);
        long total = parkQueryMapper.countExpiringContractsWithin(days);
        return PageResponse.of(records, total, 1, limit);
    }

    /**
     * 获取近12个月的合同金额月度趋势
     * 无合同签订的月份补零，保证返回完整的12个月序列
     *
     * @return 合同金额月度趋势数据（金额单位：元）
     */
    public ContractAmountTrendResponse getAmountTrend() {
        return getAmountTrend(12);
    }

    /**
     * 获取近 N 个月的合同金额月度趋势
     * 无合同签订的月份补零，保证返回完整的 N 个月序列
     *
     * @param months 统计月数（由调用方收敛边界）
     * @return 合同金额月度趋势数据（金额单位：元）
     */
    public ContractAmountTrendResponse getAmountTrend(int months) {
        Map<String, Long> amountByMonth = new HashMap<>();
        for (ContractMonthlyAmount row : parkQueryMapper.listContractAmountSinceMonths(months - 1)) {
            amountByMonth.put(row.month(), row.amount());
        }
        List<String> monthLabels = new ArrayList<>();
        List<Long> amounts = new ArrayList<>();
        YearMonth current = YearMonth.now();
        for (int i = months - 1; i >= 0; i--) {
            String month = current.minusMonths(i).toString();
            monthLabels.add(month);
            amounts.add(amountByMonth.getOrDefault(month, 0L));
        }
        return new ContractAmountTrendResponse(monthLabels, amounts);
    }

    private void validateDates(ContractUpsertRequest request) {
        java.time.LocalDate signing;
        java.time.LocalDate expiry;
        try {
            signing = java.time.LocalDate.parse(request.signingDate().trim());
            expiry = java.time.LocalDate.parse(request.expireDate().trim());
        } catch (RuntimeException invalid) {
            throw new IllegalArgumentException("合同日期须为有效的 YYYY-MM-DD 日期");
        }
        if (expiry.isBefore(signing)) {
            throw new IllegalArgumentException("到期日期不能早于签订日期");
        }
    }

    /**
     * 验证合同编号唯一性
     */
    private void validateContractNo(String contractNo, Long excludeId) {
        if (parkQueryMapper.countContractByNo(contractNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("合同编号已存在");
        }
    }

    /**
     * 获取企业名称
     */
    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }
}
