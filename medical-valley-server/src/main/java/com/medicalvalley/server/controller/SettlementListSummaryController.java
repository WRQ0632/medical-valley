package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.service.SettlementService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/**
 * 提供企业端当前用户可见资源的全量状态统计。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping("/api/settlement/list-summary")
public class SettlementListSummaryController {
    private final SettlementService settlement;
    public SettlementListSummaryController(SettlementService settlement) { this.settlement = settlement; }
    /** 企业端可见记录的总数和状态分布。 */
    public record Counts(long total, Map<String, Long> byStatus) {}
    /** 按当前企业用户的数据可见范围汇总指定资源的状态数量。
     * @param authorization 当前企业会话令牌
     * @param resource 支持的统计资源代码
     * @return 可见记录的总数和状态分布
     */
    @GetMapping("/{resource}")
    public ApiResponse<Counts> summary(@RequestHeader("Authorization") String authorization, @PathVariable String resource) {
        var counts = settlement.statusCounts(authorization.replace("Bearer ", ""), resource);
        return ApiResponse.success(new Counts(counts.values().stream().mapToLong(Long::longValue).sum(), counts));
    }
}
