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
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.ContractService;
import com.medicalvalley.server.service.DashboardService;
import com.medicalvalley.server.service.EnterpriseService;
import com.medicalvalley.server.service.FeedbackService;
import com.medicalvalley.server.service.RepairService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 管理端 AI 工具集（园区运营统计，全部只读）。
 * 权限复用管理端现有资源权限（*:view）：每个方法开头先查权限，
 * 缺权限时返回提示文本而不是抛异常，避免工具异常被框架包装给模型（对齐 SettlementTools 的错误处理风格）。
 * 工具执行在 LangChain4j 回调线程，取不到 UserContext 的 ThreadLocal，
 * 故在请求线程捕获 AuthUser 传入；UserContext 中存在 AuthUser 时优先使用（便于同步调用与单元测试）。
 */
public class ParkStatsTools {

    /** 工具异常细节只落日志；返回给模型的失败文案固定，避免泄露内部实现（如 SQL 异常） */
    private static final Logger log = LoggerFactory.getLogger(ParkStatsTools.class);

    /** 合同到期预警默认统计天数（模型未给出有效天数时使用） */
    private static final int EXPIRING_DEFAULT_DAYS = 30;

    /** 合同到期预警天数上限 */
    private static final int EXPIRING_MAX_DAYS = 365;

    /** 合同金额趋势默认统计月数 */
    private static final int TREND_DEFAULT_MONTHS = 12;

    /** 合同金额趋势月数上限 */
    private static final int TREND_MAX_MONTHS = 24;

    /** 到期合同列表单次最多返回条数 */
    private static final int EXPIRING_LIST_LIMIT = 10;

    private final DashboardService dashboardService;
    private final ContractService contractService;
    private final RepairService repairService;
    private final FeedbackService feedbackService;
    private final EnterpriseService enterpriseService;
    private final AuthUser currentUser;

    public ParkStatsTools(
            DashboardService dashboardService,
            ContractService contractService,
            RepairService repairService,
            FeedbackService feedbackService,
            EnterpriseService enterpriseService,
            AuthUser currentUser) {
        this.dashboardService = dashboardService;
        this.contractService = contractService;
        this.repairService = repairService;
        this.feedbackService = feedbackService;
        this.enterpriseService = enterpriseService;
        this.currentUser = currentUser;
    }

    /**
     * 获取园区运营总览（企业数、使用率、待办指标）。
     * @return 总览指标的文本摘要
     */
    @Tool("获取园区运营总览：入驻企业总数、场地使用率、车位使用率、待处理报修数、待审批入驻申请数、即将到期合同数、未读反馈数")
    public String getOperationOverview() {
        // 运营总览接口（DashboardController）在现有权限体系中挂 space:view，此处对齐
        String denied = denyIfNoPermission("space:view", "运营总览");
        if (denied != null) {
            return denied;
        }
        try {
            DashboardOverviewResponse overview = dashboardService.getDashboardOverview();
            return "园区运营总览：\n"
                + "- 入驻企业总数：" + overview.enterpriseCount() + " 家\n"
                + "- 场地使用率：" + overview.spaceUsageRate() + "%\n"
                + "- 车位使用率：" + overview.parkingUsageRate() + "%\n"
                + "- 待处理报修：" + overview.pendingRepairCount() + " 条\n"
                + "- 待审批入驻申请：" + overview.pendingApplyCount() + " 条\n"
                + "- 即将到期合同：" + overview.expiringContractCount() + " 份\n"
                + "- 未读反馈：" + overview.unreadFeedbackCount() + " 条";
        } catch (Exception e) {
            log.warn("查询运营总览失败", e);
            return "查询运营总览失败，请稍后重试";
        }
    }

    /**
     * 查询未来 N 天内即将到期的合同（到期预警）。
     * @param days 统计天数，默认 30，范围 1~365，越界自动纠正
     * @return 到期合同列表的文本摘要
     */
    @Tool("查询未来指定天数内即将到期的合同（合同到期预警），返回合同编号、企业、金额、到期日期")
    public String listExpiringContracts(@P("统计未来多少天内到期的合同，默认 30 天，范围 1~365") int days) {
        String denied = denyIfNoPermission("contract:view", "合同信息");
        if (denied != null) {
            return denied;
        }
        int effectiveDays = days <= 0 ? EXPIRING_DEFAULT_DAYS : Math.min(days, EXPIRING_MAX_DAYS);
        try {
            PageResponse<ContractItem> page = contractService.listExpiringContracts(effectiveDays, EXPIRING_LIST_LIMIT);
            if (page.records().isEmpty()) {
                return "未来 " + effectiveDays + " 天内没有即将到期的合同。";
            }
            StringBuilder sb = new StringBuilder("未来 " + effectiveDays + " 天内共有 " + page.total() + " 份合同即将到期");
            if (page.total() > page.records().size()) {
                sb.append("，以下按到期时间列出前 ").append(page.records().size()).append(" 份");
            }
            sb.append("：\n");
            for (ContractItem item : page.records()) {
                sb.append("- 合同编号 ").append(item.contractNo())
                    .append("，企业 ").append(item.enterpriseName())
                    .append("，类型 ").append(item.contractType())
                    .append("，金额 ").append(item.amount()).append(" 元")
                    .append("，到期日期 ").append(item.expireDate())
                    .append("，状态 ").append(contractStatusLabel(item.status()))
                    .append("\n");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            log.warn("查询到期合同失败", e);
            return "查询到期合同失败，请稍后重试";
        }
    }

    /**
     * 查询近 N 个月的合同金额月度趋势。
     * @param months 统计月数，默认 12，范围 1~24，越界自动纠正
     * @return 月度金额趋势的文本摘要
     */
    @Tool("查询合同金额月度趋势，返回近几个月每月合同金额合计（单位：元）")
    public String getContractAmountTrend(@P("统计近多少个月的合同金额趋势，默认 12 个月，范围 1~24") int months) {
        String denied = denyIfNoPermission("contract:view", "合同信息");
        if (denied != null) {
            return denied;
        }
        int effectiveMonths = months <= 0 ? TREND_DEFAULT_MONTHS : Math.min(months, TREND_MAX_MONTHS);
        try {
            ContractAmountTrendResponse trend = contractService.getAmountTrend(effectiveMonths);
            StringBuilder sb = new StringBuilder("近 " + effectiveMonths + " 个月合同金额趋势（单位：元）：\n");
            long total = 0;
            for (int i = 0; i < trend.months().size(); i++) {
                sb.append("- ").append(trend.months().get(i)).append("：").append(trend.amounts().get(i)).append("\n");
                total += trend.amounts().get(i);
            }
            sb.append("合计：").append(total).append(" 元");
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询合同金额趋势失败", e);
            return "查询合同金额趋势失败，请稍后重试";
        }
    }

    /**
     * 获取报修工单全量统计，包括状态、进度和基于实际时间的平均耗时及有效样本数。
     * @return 报修统计的文本摘要
     */
    @Tool("获取全量报修工单统计：各状态数量、完成率、处理中平均进度、平均响应时间和平均完成耗时（分钟）及各自有效样本数；未知时间显示未记录，不是工作时段SLA")
    public String getRepairStats() {
        String denied = denyIfNoPermission("repair:view", "报修工单");
        if (denied != null) {
            return denied;
        }
        try {
            RepairStatsResponse stats = repairService.getRepairStats();
            int total = stats.pendingCount() + stats.processingCount() + stats.completedCount() + stats.timeoutCount();
            var timing = stats.timing();
            return "报修工单统计（共 " + total + " 条）：\n"
                + "- 待处理：" + stats.pendingCount() + " 条\n"
                + "- 处理中：" + stats.processingCount() + " 条\n"
                + "- 已完成：" + stats.completedCount() + " 条\n"
                + "- 超时：" + stats.timeoutCount() + " 条\n"
                + "- 完成率：" + stats.completionRate() + "%\n"
                + "- 处理中工单平均进度：" + stats.avgProgress() + "%\n"
                + repairTimingLine("平均响应时间", timing == null ? 0 : timing.responseSampleCount(),
                    timing == null ? null : timing.avgResponseMinutes()) + "\n"
                + repairTimingLine("平均完成耗时", timing == null ? 0 : timing.completionSampleCount(),
                    timing == null ? null : timing.avgCompletionMinutes()) + "\n"
                + "时效口径：全量工单；响应为系统接收至首次处理，完成为系统接收至完成；"
                + "仅计已记录且非负的时间，完成样本仅含已完成工单；不代表工作时段SLA或维修劳动时长。";
        } catch (Exception e) {
            log.warn("查询报修统计失败", e);
            return "查询报修统计失败，请稍后重试";
        }
    }

    /** 样本数与平均数分别保留；零分钟有效，零样本、未知或非法平均数不伪造为零。 */
    private static String repairTimingLine(String label, long samples, Double minutes) {
        String duration = samples > 0 && minutes != null && Double.isFinite(minutes) && minutes >= 0
            ? String.format(Locale.ROOT, "%.1f 分钟", minutes) : "未记录";
        return "- " + label + "：" + duration + "（有效样本：" + Math.max(0, samples) + " 条）";
    }

    /**
     * 获取反馈处理时效统计（按类型平均处理时长）。
     * @return 反馈时效统计的文本摘要
     */
    @Tool("获取意见反馈处理时效统计：全部反馈的平均处理时长及各反馈类型的平均处理时长（单位：小时）")
    public String getFeedbackProcessStats() {
        String denied = denyIfNoPermission("feedback:view", "反馈信息");
        if (denied != null) {
            return denied;
        }
        try {
            FeedbackProcessTimeStatsResponse stats = feedbackService.getProcessTimeStats();
            StringBuilder sb = new StringBuilder("反馈处理时效统计：\n")
                .append("- 全部反馈平均处理时长：").append(formatHours(stats.averageProcessTime())).append(" 小时");
            if (stats.byType().isEmpty()) {
                sb.append("\n- 暂无按类型统计数据");
            } else {
                for (FeedbackTypeProcessTime row : stats.byType()) {
                    sb.append("\n- 类型 ").append(row.type())
                        .append("：平均 ").append(formatHours(row.avgProcessTime())).append(" 小时");
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询反馈统计失败", e);
            return "查询反馈统计失败，请稍后重试";
        }
    }

    /**
     * 获取入驻企业行业/规模分布统计。
     * @return 企业分布的文本摘要
     */
    @Tool("获取入驻企业分布统计：按行业、按规模、按状态的企业数量")
    public String getEnterpriseDistribution() {
        String denied = denyIfNoPermission("enterprise:view", "企业信息");
        if (denied != null) {
            return denied;
        }
        try {
            EnterpriseDistributionResponse distribution = enterpriseService.getDistribution();
            StringBuilder sb = new StringBuilder("企业分布统计：\n按行业分布：");
            if (distribution.industries().isEmpty()) {
                sb.append("\n- 暂无数据");
            } else {
                for (EnterpriseIndustryCount row : distribution.industries()) {
                    sb.append("\n- ").append(row.industry()).append("：").append(row.count()).append(" 家");
                }
            }
            sb.append("\n按规模分布：");
            if (distribution.scales().isEmpty()) {
                sb.append("\n- 暂无数据");
            } else {
                for (EnterpriseScaleCount row : distribution.scales()) {
                    sb.append("\n- ").append(row.scale()).append("：").append(row.count()).append(" 家");
                }
            }
            sb.append("\n按状态分布：");
            if (distribution.statuses().isEmpty()) {
                sb.append("\n- 暂无数据");
            } else {
                for (EnterpriseStatusCount row : distribution.statuses()) {
                    sb.append("\n- ").append(row.status()).append("：").append(row.count()).append(" 家");
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询企业分布失败", e);
            return "查询企业分布失败，请稍后重试";
        }
    }

    /**
     * 获取场地使用率与车位使用率。
     * @return 使用率的文本摘要
     */
    @Tool("获取场地使用率与车位使用率")
    public String getSpaceAndParkingUsage() {
        String denied = denyIfNoPermission("space:view", "场地信息");
        if (denied != null) {
            return denied;
        }
        denied = denyIfNoPermission("parking:view", "车位信息");
        if (denied != null) {
            return denied;
        }
        try {
            DashboardOverviewResponse overview = dashboardService.getDashboardOverview();
            return "使用率统计：\n"
                + "- 场地使用率：" + overview.spaceUsageRate() + "%\n"
                + "- 车位使用率：" + overview.parkingUsageRate() + "%";
        } catch (Exception e) {
            log.warn("查询使用率失败", e);
            return "查询使用率失败，请稍后重试";
        }
    }

    /**
     * 权限检查：UserContext 中有 AuthUser 时优先使用，否则用请求线程捕获的用户。
     * @param permission 需要的资源权限（如 contract:view）
     * @param resource 资源名称（用于提示文本）
     * @return 无权限时的提示文本；有权限时返回 null
     */
    private String denyIfNoPermission(String permission, String resource) {
        Object contextUser = UserContext.getCurrentUser();
        AuthUser user = contextUser instanceof AuthUser authUser ? authUser : currentUser;
        if (user == null || !user.permissions().contains(permission)) {
            return "没有查看" + resource + "的权限";
        }
        return null;
    }

    private static String formatHours(double hours) {
        return String.format(Locale.ROOT, "%.1f", hours);
    }

    private static String contractStatusLabel(String status) {
        return switch (status == null ? "" : status) {
            case "active" -> "生效中";
            case "expiring" -> "即将到期";
            case "expired" -> "已过期";
            default -> status;
        };
    }
}
