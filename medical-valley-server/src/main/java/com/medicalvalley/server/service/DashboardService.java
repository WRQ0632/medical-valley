package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.mapper.DashboardQueries.MonthlyCount;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import java.util.List;
import java.time.YearMonth;
import java.util.Map;
import java.util.stream.Collectors;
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
     * 包含合同签订趋势、企业增长、报修类型分布、车位使用率等图表数据
     *
     * @return 图表数据
     */
    public DashboardChartDataResponse getChartData() {
        YearMonth current = YearMonth.now();
        List<String> months = java.util.stream.IntStream.range(0, 6)
            .mapToObj(i -> current.minusMonths(5 - i).toString()).toList();
        var start = current.minusMonths(5).atDay(1);
        var end = current.plusMonths(1).atDay(1);
        int[] contractTrendData = alignMonths(months, parkQueryMapper.listContractTrendByMonth(start, end));
        int[] enterpriseGrowthData = alignMonths(months, parkQueryMapper.listEnterpriseGrowthByMonth(start, end));
        int[] repairTypeDistribution = buildRepairTypeDistribution();
        int parkingUsageRate = calculateParkingUsageRate();

        return new DashboardChartDataResponse(
            months,
            contractTrendData,
            enterpriseGrowthData,
            repairTypeDistribution,
            parkingUsageRate
        );
    }

    /** 按月份键对齐稀疏聚合，缺失月份补零。 */
    private int[] alignMonths(List<String> months, List<MonthlyCount> rows) {
        Map<String, Integer> counts = rows.stream().collect(Collectors.toMap(
            MonthlyCount::month, MonthlyCount::count));
        return months.stream().mapToInt(month -> counts.getOrDefault(month, 0)).toArray();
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
