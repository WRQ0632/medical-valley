package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final ParkQueryMapper parkQueryMapper;

    public DashboardService(ParkQueryMapper parkQueryMapper) {
        this.parkQueryMapper = parkQueryMapper;
    }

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

    private int[] buildSpaceTrendData() {
        List<Integer> contractTrend = parkQueryMapper.listContractTrendByMonth();
        int[] data = new int[6];
        int totalSpaces = parkQueryMapper.countSpaces();

        if (contractTrend == null || contractTrend.isEmpty()) {
            int usedSpaces = parkQueryMapper.countUsedSpaces();
            int currentRate = totalSpaces == 0 ? 0 : Math.round(usedSpaces * 100.0f / totalSpaces);
            for (int i = 0; i < 6; i++) {
                int variance = (int) (Math.random() * 10) - 5;
                data[i] = Math.max(30, Math.min(100, currentRate + variance - (5 - i) * 2));
            }
        } else {
            int maxContracts = contractTrend.stream().max(Integer::compareTo).orElse(1);
            for (int i = 0; i < 6; i++) {
                if (i < contractTrend.size()) {
                    data[i] = Math.round(contractTrend.get(i) * 100.0f / maxContracts);
                } else {
                    data[i] = 50;
                }
            }
        }
        return data;
    }

    private int[] buildEnterpriseGrowthData() {
        List<Integer> growthData = parkQueryMapper.listEnterpriseGrowthByMonth();
        int[] data = new int[6];

        if (growthData == null || growthData.isEmpty()) {
            int currentCount = parkQueryMapper.countEnterprises();
            for (int i = 5; i >= 0; i--) {
                int monthlyNew = (int) (Math.random() * 5) + 2;
                currentCount -= monthlyNew;
                data[5 - i] = monthlyNew;
            }
        } else {
            for (int i = 0; i < 6; i++) {
                if (i < growthData.size()) {
                    data[i] = growthData.get(i);
                } else {
                    data[i] = (int) (Math.random() * 5) + 2;
                }
            }
        }
        return data;
    }

    private int[] buildRepairTypeDistribution() {
        return new int[] {
            parkQueryMapper.countRepairsByTypeWater(),
            parkQueryMapper.countRepairsByTypeAc(),
            parkQueryMapper.countRepairsByTypeFire(),
            parkQueryMapper.countRepairsByTypeAccess(),
            parkQueryMapper.countRepairsByTypeOther()
        };
    }

    private int calculateParkingUsageRate() {
        int totalParking = parkQueryMapper.countParkingSpaces();
        int occupiedParking = parkQueryMapper.countOccupiedParking();
        return totalParking == 0 ? 0 : Math.round(occupiedParking * 100.0f / totalParking);
    }
}
