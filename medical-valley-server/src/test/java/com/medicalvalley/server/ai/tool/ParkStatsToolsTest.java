package com.medicalvalley.server.ai.tool;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.contract.ContractAmountTrendResponse;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseDistributionResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseIndustryCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseScaleCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseStatusCount;
import com.medicalvalley.server.modules.feedback.FeedbackProcessTimeStatsResponse;
import com.medicalvalley.server.modules.feedback.FeedbackTypeProcessTime;
import com.medicalvalley.server.modules.repair.RepairStatsResponse;
import com.medicalvalley.server.modules.repair.RepairTimingStats;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.ContractService;
import com.medicalvalley.server.service.DashboardService;
import com.medicalvalley.server.service.EnterpriseService;
import com.medicalvalley.server.service.FeedbackService;
import com.medicalvalley.server.service.RepairService;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 管理端统计工具的纯单元测试（Mockito，不依赖数据库与真实模型）。 */
class ParkStatsToolsTest {

    private DashboardService dashboardService;
    private ContractService contractService;
    private RepairService repairService;
    private FeedbackService feedbackService;
    private EnterpriseService enterpriseService;
    private ParkStatsTools tools;

    @BeforeEach void setUp() {
        dashboardService = mock(DashboardService.class);
        contractService = mock(ContractService.class);
        repairService = mock(RepairService.class);
        feedbackService = mock(FeedbackService.class);
        enterpriseService = mock(EnterpriseService.class);
        // 请求线程捕获的用户（park 角色拥有全部 *:view 权限）
        tools = new ParkStatsTools(dashboardService, contractService, repairService, feedbackService, enterpriseService,
            new AuthUser("管理员", "park", 1L));
        UserContext.clear();
    }

    @AfterEach void tearDown() {
        UserContext.clear();
    }

    @Test void operationOverviewReturnsKeyMetrics() {
        when(dashboardService.getDashboardOverview()).thenReturn(new DashboardOverviewResponse(12, 75, 60, 3, 2, 1, 4));
        String result = tools.getOperationOverview();
        assertTrue(result.contains("12 家"));
        assertTrue(result.contains("场地使用率：75%"));
        assertTrue(result.contains("车位使用率：60%"));
        assertTrue(result.contains("待处理报修：3 条"));
        assertTrue(result.contains("待审批入驻申请：2 条"));
        assertTrue(result.contains("即将到期合同：1 份"));
        assertTrue(result.contains("未读反馈：4 条"));
    }

    @Test void expiringContractsReturnsListWithKeyFields() {
        when(contractService.listExpiringContracts(eq(30), anyInt())).thenReturn(PageResponse.of(List.of(
            new ContractItem(1, "HT2026001", 1L, "测试企业", "租赁合同", "2026-01-01", "2026-11-01", "expiring", 120000)), 2, 1, 10));
        String result = tools.listExpiringContracts(30);
        assertTrue(result.contains("未来 30 天内共有 2 份合同即将到期"));
        assertTrue(result.contains("HT2026001"));
        assertTrue(result.contains("测试企业"));
        assertTrue(result.contains("120000 元"));
        assertTrue(result.contains("即将到期"));
    }

    @Test void expiringContractsEmptyAndOutOfRangeDaysAreCorrected() {
        when(contractService.listExpiringContracts(anyInt(), anyInt())).thenReturn(PageResponse.of(List.of()));
        assertTrue(tools.listExpiringContracts(0).contains("未来 30 天内没有即将到期的合同"));
        verify(contractService).listExpiringContracts(eq(30), anyInt());
        tools.listExpiringContracts(999);
        verify(contractService).listExpiringContracts(eq(365), anyInt());
    }

    @Test void amountTrendReturnsMonthlySeriesAndTotal() {
        when(contractService.getAmountTrend(6)).thenReturn(new ContractAmountTrendResponse(
            List.of("2026-05", "2026-06"), List.of(100L, 200L)));
        String result = tools.getContractAmountTrend(6);
        assertTrue(result.contains("近 6 个月合同金额趋势"));
        assertTrue(result.contains("2026-05：100"));
        assertTrue(result.contains("2026-06：200"));
        assertTrue(result.contains("合计：300 元"));
    }

    @Test void amountTrendOutOfRangeMonthsAreCorrected() {
        when(contractService.getAmountTrend(anyInt())).thenReturn(new ContractAmountTrendResponse(List.of(), List.of()));
        tools.getContractAmountTrend(0);
        verify(contractService).getAmountTrend(12);
        tools.getContractAmountTrend(99);
        verify(contractService).getAmountTrend(24);
    }

    @Test void repairStatsReturnsStatusCountsAndRates() {
        when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(5, 3, 20, 1, 45, 69));
        String result = tools.getRepairStats();
        assertTrue(result.contains("共 29 条"));
        assertTrue(result.contains("待处理：5 条"));
        assertTrue(result.contains("完成率：69%"));
        assertTrue(result.contains("处理中工单平均进度：45%"));
        assertTrue(result.contains("平均响应时间：未记录（有效样本：0 条）"));
        assertTrue(result.contains("平均完成耗时：未记录（有效样本：0 条）"));
    }

    @Test void repairStatsReturnsActualTimingAndIndependentSampleCounts() {
        when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(5, 3, 20, 1, 45, 69,
            new RepairTimingStats(3, 12.5, 2, 456.8)));
        String result = tools.getRepairStats();
        assertTrue(result.contains("平均响应时间：12.5 分钟（有效样本：3 条）"));
        assertTrue(result.contains("平均完成耗时：456.8 分钟（有效样本：2 条）"));
        assertTrue(result.contains("系统接收至首次处理"));
        assertTrue(result.contains("系统接收至完成"));
        assertTrue(result.contains("全量工单"));
        assertTrue(result.contains("不代表工作时段SLA或维修劳动时长"));
        verify(repairService).getRepairStats();
    }

    @Test void repairStatsWithNoSamplesDoesNotInventZeroDuration() {
        when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(0, 0, 20, 0, 0, 100,
            new RepairTimingStats(0, null, 0, 0.0)));
        String result = tools.getRepairStats();
        assertTrue(result.contains("平均响应时间：未记录（有效样本：0 条）"));
        assertTrue(result.contains("平均完成耗时：未记录（有效样本：0 条）"));
        assertFalse(result.contains("0.0 分钟"));
        assertFalse(result.contains("有效样本：20 条"));
    }

    @Test void repairStatsPreservesValidZeroMinutes() {
        when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(0, 0, 3, 0, 0, 100,
            new RepairTimingStats(1, 0.0, 3, 0.0)));
        String result = tools.getRepairStats();
        assertTrue(result.contains("平均响应时间：0.0 分钟（有效样本：1 条）"));
        assertTrue(result.contains("平均完成耗时：0.0 分钟（有效样本：3 条）"));
        assertFalse(result.contains("未记录"));
    }

    @Test void missingResponseDoesNotHideKnownCompletionTiming() {
        when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(0, 0, 5, 0, 0, 100,
            new RepairTimingStats(2, null, 5, 90.5)));
        String result = tools.getRepairStats();
        assertTrue(result.contains("平均响应时间：未记录（有效样本：2 条）"));
        assertTrue(result.contains("平均完成耗时：90.5 分钟（有效样本：5 条）"));
    }

    @Test void invalidTimingNeverLeaksAsNumericDuration() {
        for (double invalid : new double[]{-1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(0, 0, 2, 0, 0, 100,
                new RepairTimingStats(2, invalid, 2, invalid)));
            String result = tools.getRepairStats();
            assertTrue(result.contains("平均响应时间：未记录（有效样本：2 条）"));
            assertTrue(result.contains("平均完成耗时：未记录（有效样本：2 条）"));
        }
    }

    @Test void timingUsesStableDecimalNotationRegardlessOfServerLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            when(repairService.getRepairStats()).thenReturn(new RepairStatsResponse(0, 0, 1, 0, 0, 100,
                new RepairTimingStats(1, 12.5, 1, 30.5)));
            String result = tools.getRepairStats();
            assertTrue(result.contains("12.5 分钟"));
            assertTrue(result.contains("30.5 分钟"));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test void feedbackStatsReturnsAverageAndByType() {
        when(feedbackService.getProcessTimeStats()).thenReturn(new FeedbackProcessTimeStatsResponse(5.5,
            List.of(new FeedbackTypeProcessTime("投诉", 8.0))));
        String result = tools.getFeedbackProcessStats();
        assertTrue(result.contains("全部反馈平均处理时长：5.5 小时"));
        assertTrue(result.contains("投诉"));
        assertTrue(result.contains("8.0 小时"));
    }

    @Test void enterpriseDistributionReturnsIndustryAndScale() {
        when(enterpriseService.getDistribution()).thenReturn(new EnterpriseDistributionResponse(
            List.of(new EnterpriseIndustryCount("生物医药", 8)),
            List.of(new EnterpriseScaleCount("大型", 2)),
            List.of(new EnterpriseStatusCount("active", 7), new EnterpriseStatusCount("pending", 1))));
        String result = tools.getEnterpriseDistribution();
        assertTrue(result.contains("生物医药：8 家"));
        assertTrue(result.contains("大型：2 家"));
        assertTrue(result.contains("active：7 家"));
    }

    @Test void spaceAndParkingUsageReturnsBothRates() {
        when(dashboardService.getDashboardOverview()).thenReturn(new DashboardOverviewResponse(12, 75, 60, 3, 2, 1, 4));
        String result = tools.getSpaceAndParkingUsage();
        assertTrue(result.contains("场地使用率：75%"));
        assertTrue(result.contains("车位使用率：60%"));
    }

    @Test void roleWithoutViewPermissionGetsDenialTextInsteadOfException() {
        // 权限集不含任何 *:view 的角色（AuthUser 未定义的角色权限为空集）
        UserContext.setCurrentUser(new AuthUser("访客", "guest", 2L));
        assertEquals("没有查看合同信息的权限", tools.listExpiringContracts(30));
        assertEquals("没有查看合同信息的权限", tools.getContractAmountTrend(12));
        assertEquals("没有查看企业信息的权限", tools.getEnterpriseDistribution());
        assertEquals("没有查看报修工单的权限", tools.getRepairStats());
        assertEquals("没有查看反馈信息的权限", tools.getFeedbackProcessStats());
        assertEquals("没有查看运营总览的权限", tools.getOperationOverview());
        assertEquals("没有查看场地信息的权限", tools.getSpaceAndParkingUsage());
        verifyNoInteractions(contractService, enterpriseService, repairService, feedbackService, dashboardService);
    }

    @Test void propertyRoleWithReadOnlyViewPermissionCanReadStats() {
        // property 角色对合同/企业只有只读权限，只读统计工具应正常返回数据
        UserContext.setCurrentUser(new AuthUser("物业", "property", 3L));
        when(contractService.listExpiringContracts(eq(30), anyInt())).thenReturn(PageResponse.of(List.of(
            new ContractItem(1, "HT2026001", 1L, "测试企业", "租赁合同", "2026-01-01", "2026-11-01", "expiring", 120000)), 1, 1, 10));
        assertTrue(tools.listExpiringContracts(30).contains("HT2026001"));
        when(enterpriseService.getDistribution()).thenReturn(new EnterpriseDistributionResponse(
            List.of(new EnterpriseIndustryCount("生物医药", 8)), List.of(), List.of()));
        assertTrue(tools.getEnterpriseDistribution().contains("生物医药：8 家"));
    }

    @Test void emptyUserContextWithoutCapturedUserReturnsDenial() {
        var anonymous = new ParkStatsTools(dashboardService, contractService, repairService, feedbackService, enterpriseService, null);
        assertEquals("没有查看运营总览的权限", anonymous.getOperationOverview());
        assertEquals("没有查看合同信息的权限", anonymous.listExpiringContracts(30));
        assertEquals("没有查看报修工单的权限", anonymous.getRepairStats());
        verifyNoInteractions(dashboardService, contractService, repairService);
    }

    @Test void serviceFailureReturnsFailureTextInsteadOfThrowing() {
        when(repairService.getRepairStats()).thenThrow(new IllegalStateException("数据库不可用"));
        // 异常分支返回固定文案，不拼接异常 message（避免向模型/用户泄露内部细节）
        String result = tools.getRepairStats();
        assertEquals("查询报修统计失败，请稍后重试", result);
        assertFalse(result.contains("数据库不可用"));
    }
}
