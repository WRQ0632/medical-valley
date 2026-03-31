package com.medicalvalley.server.modules.dashboard;

public record DashboardOverviewResponse(
    int enterpriseCount,
    int spaceUsageRate,
    int parkingUsageRate,
    int pendingRepairCount,
    long pendingApplyCount,
    long expiringContractCount,
    long unreadFeedbackCount
) {
}
