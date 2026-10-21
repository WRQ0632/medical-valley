package com.medicalvalley.server.ai.tool;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.settlement.SettlementApplyItem;
import com.medicalvalley.server.modules.settlement.SettlementContractItem;
import com.medicalvalley.server.modules.settlement.SettlementRepairItem;
import com.medicalvalley.server.service.SettlementService;
import dev.langchain4j.agent.tool.Tool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 企业端 AI 工具集。
 * 每个实例绑定一次请求的登录凭证（token 在请求线程取出后传入，
 * 因为工具执行在异步线程，取不到 UserContext 的 ThreadLocal）。
 * 数据隔离由 SettlementService 保证（enterprise_id 为主、名称兜底），只能查本企业数据。
 */
public class SettlementTools {

    /** 工具异常细节只落日志；返回给模型的失败文案固定，避免泄露内部实现（如 SQL 异常） */
    private static final Logger log = LoggerFactory.getLogger(SettlementTools.class);

    /** 每次工具调用返回的最大条数 */
    private static final int TOOL_PAGE_SIZE = 5;

    private final SettlementService settlementService;
    private final String token;

    public SettlementTools(SettlementService settlementService, String token) {
        this.settlementService = settlementService;
        this.token = token;
    }

    /**
     * 查询当前登录企业最近的入驻申请记录。
     * @return 申请列表的文本摘要
     */
    @Tool("查询当前登录企业最近的入驻申请记录，返回申请编号、状态、提交时间")
    public String listMyApplies() {
        try {
            PageResponse<SettlementApplyItem> page = settlementService.listApplies(token, 1, TOOL_PAGE_SIZE);
            if (page.records().isEmpty()) {
                return "当前企业暂无入驻申请记录。";
            }
            StringBuilder sb = new StringBuilder("共 " + page.total() + " 条申请，最近 " + page.records().size() + " 条：\n");
            for (SettlementApplyItem item : page.records()) {
                sb.append("- 申请编号 ").append(item.applyNo())
                    .append("，状态 ").append(applyStatusLabel(item.status()))
                    .append("，提交时间 ").append(item.submitTime())
                    .append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询申请记录失败", e);
            return "查询申请记录失败，请稍后重试";
        }
    }

    /**
     * 查询当前登录企业的合同列表。
     * @return 合同列表的文本摘要
     */
    @Tool("查询当前登录企业的合同列表，返回合同编号、类型、金额、状态、到期日期")
    public String listMyContracts() {
        try {
            PageResponse<SettlementContractItem> page = settlementService.listContracts(token, 1, TOOL_PAGE_SIZE);
            if (page.records().isEmpty()) {
                return "当前企业暂无合同记录。";
            }
            StringBuilder sb = new StringBuilder("共 " + page.total() + " 份合同，最近 " + page.records().size() + " 份：\n");
            for (SettlementContractItem item : page.records()) {
                sb.append("- 合同编号 ").append(item.contractNo())
                    .append("，类型 ").append(item.contractType())
                    .append("，金额 ").append(item.amount()).append(" 元")
                    .append("，状态 ").append(contractStatusLabel(item.status()))
                    .append("，到期日期 ").append(item.expireDate())
                    .append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询合同记录失败", e);
            return "查询合同记录失败，请稍后重试";
        }
    }

    /**
     * 查询当前登录企业的报修工单列表。
     * @return 工单列表的文本摘要
     */
    @Tool("查询当前登录企业的报修工单列表，返回工单编号、类型、状态、处理进度、处理人")
    public String listMyRepairs() {
        try {
            PageResponse<SettlementRepairItem> page = settlementService.listRepairs(token, 1, TOOL_PAGE_SIZE);
            if (page.records().isEmpty()) {
                return "当前企业暂无报修工单。";
            }
            StringBuilder sb = new StringBuilder("共 " + page.total() + " 条工单，最近 " + page.records().size() + " 条：\n");
            for (SettlementRepairItem item : page.records()) {
                sb.append("- 工单编号 ").append(item.repairNo())
                    .append("，类型 ").append(item.type())
                    .append("，状态 ").append(repairStatusLabel(item.status()))
                    .append("，进度 ").append(item.progress()).append("%")
                    .append("，处理人 ").append(item.handler() == null ? "未分配" : item.handler())
                    .append("\n");
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("查询报修工单失败", e);
            return "查询报修工单失败，请稍后重试";
        }
    }

    private static String applyStatusLabel(String status) {
        return switch (status == null ? "" : status) {
            case "pending" -> "待审核";
            case "processing" -> "审核中";
            case "approved" -> "已通过";
            case "rejected" -> "已拒绝";
            default -> status;
        };
    }

    private static String contractStatusLabel(String status) {
        return switch (status == null ? "" : status) {
            case "active" -> "生效中";
            case "expiring" -> "即将到期";
            case "expired" -> "已过期";
            default -> status;
        };
    }

    private static String repairStatusLabel(String status) {
        return switch (status == null ? "" : status) {
            case "pending" -> "待处理";
            case "processing" -> "处理中";
            case "completed" -> "已完成";
            case "timeout" -> "超时";
            default -> status;
        };
    }
}
