package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.service.SettlementService;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settlement/list-summary")
public class SettlementListSummaryController {
    private final SettlementService settlement;
    public SettlementListSummaryController(SettlementService settlement) { this.settlement = settlement; }
    public record Counts(long total, Map<String, Long> byStatus) {}
    @GetMapping("/{resource}")
    public ApiResponse<Counts> summary(@RequestHeader("Authorization") String authorization, @PathVariable String resource) {
        var counts = settlement.statusCounts(authorization.replace("Bearer ", ""), resource);
        return ApiResponse.success(new Counts(counts.values().stream().mapToLong(Long::longValue).sum(), counts));
    }
}
