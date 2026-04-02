package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 仪表盘服务
 * 提供园区管理系统的数据统计和图表展示功能
 */
@Service
public class DashboardService {

    private final ParkQueryMapper parkQueryMapper;

    public DashboardService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

    /**
     * 获取仪表盘概览数据
     * 包含企业数量、场地使用率、车位使用率、待处理报修、待审批申请、
     * 即将到期合同、未读反馈等核心指标
     *
     * @return 仪表盘概览数据
     */
    public DashboardOverviewResponse getDashboardOverview() {
        int enterpriseCount = parkQueryMapper.countEnterprises();
        int totalSpaces = parkQueryMapper.countSpaces();
        int usedSpaces = parkQueryMapper.countUsedSpaces();
        int totalParkingSpaces = parkQueryMapper.countParkingSpaces();
        int occupiedParking = parkQueryMapper.countOccupiedParking();
        int spaceUsageRate = totalSpaces == 0 ? 0 : Math.round(usedSpaces * 100.0f / totalSpaces);
        int parkingUsageRate = totalParkingSpaces == 0 ? 0 : Math.round(occupiedParking * 100.0f / totalParkingSpaces);
        int pendingRepairCount = parkQueryMapper.countPendingRepairs();
        long pendingApplyCount = parkQueryMapper.countPendingApplies();
        long expiringContractCount = parkQueryMapper.countExpiringContracts();
        long unreadFeedbackCount = parkQueryMapper.countUnreadFeedback();
        return new DashboardOverviewResponse(
            enterpriseCount,
            spaceUsageRate,
            parkingUsageRate,
            pendingRepairCount,
            pendingApplyCount,
            expiringContractCount,
            unreadFeedbackCount
        );
    }

    /**
     * 获取仪表盘图表数据
     * 包含场地趋势、企业增长、报修类型分布、车位使用率等图表数据
     *
     * @return 图表数据
     */
    public DashboardChartDataResponse getChartData() {
        int[] spaceTrendData = buildSpaceTrendData();
        int[] enterpriseGrowthData = buildEnterpriseGrowthData();
        int[] repairTypeDistribution = buildRepairTypeDistribution();
        int parkingUsageRate = calculateParkingUsageRate();

        return new DashboardChartDataResponse(
            spaceTrendData,
            enterpriseGrowthData,
            repairTypeDistribution,
            parkingUsageRate
        );
    }

    /**
     * 构建场地趋势数据
     * 基于近6个月合同数量计算场地使用率趋势
     */
    private int[] buildSpaceTrendData() {
        List<Integer> contractTrend = parkQueryMapper.listContractTrendByMonth();
        int[] data = new int[6];

        if (contractTrend == null || contractTrend.isEmpty()) {
            return data;
        }
        int maxContracts = contractTrend.stream().max(Integer::compareTo).orElse(1);
        if (maxContracts == 0) maxContracts = 1;
        for (int i = 0; i < 6; i++) {
            if (i < contractTrend.size()) {
                data[i] = Math.round(contractTrend.get(i) * 100.0f / maxContracts);
            }
        }
        return data;
    }

    /**
     * 构建企业增长数据
     * 统计近6个月每月新增企业数量
     */
    private int[] buildEnterpriseGrowthData() {
        List<Integer> growthData = parkQueryMapper.listEnterpriseGrowthByMonth();
        int[] data = new int[6];

        if (growthData == null || growthData.isEmpty()) {
            return data;
        }
        for (int i = 0; i < 6; i++) {
            if (i < growthData.size()) {
                data[i] = growthData.get(i);
            }
        }
        return data;
    }

    /**
     * 构建报修类型分布数据
     * 统计各类报修（水电、空调、消防、门禁、其他）的数量
     */
    private int[] buildRepairTypeDistribution() {
        return new int[] {
            parkQueryMapper.countRepairsByTypeWater(),
            parkQueryMapper.countRepairsByTypeAc(),
            parkQueryMapper.countRepairsByTypeFire(),
            parkQueryMapper.countRepairsByTypeAccess(),
            parkQueryMapper.countRepairsByTypeOther()
        };
    }

    /**
     * 计算车位使用率
     */
    private int calculateParkingUsageRate() {
        int totalParking = parkQueryMapper.countParkingSpaces();
        int occupiedParking = parkQueryMapper.countOccupiedParking();
        return totalParking == 0 ? 0 : Math.round(occupiedParking * 100.0f / totalParking);
    }
}
