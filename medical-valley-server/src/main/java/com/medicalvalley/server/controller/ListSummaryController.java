package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.mapper.ListSummaryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/list-summary")
public class ListSummaryController {
    private final ListSummaryMapper mapper;
    public ListSummaryController(ListSummaryMapper mapper) { this.mapper = mapper; }
    public record Summary(long total, BigDecimal amount, long nearExpiryCount, long todayLoginCount,
                          Map<String, Long> byStatus, Map<String, Long> byType) {}

    @GetMapping("/{resource}")
    @Transactional(readOnly = true)
    public ApiResponse<Summary> summary(@PathVariable String resource) {
        ListSummaryMapper.Sql.table(resource); // 先拒绝不在白名单内的资源。
        if (!(UserContext.getCurrentUser() instanceof AuthUser user)
                || !user.permissions().contains(resource + ":view")) throw new SecurityException("无权查看该统计");
        var totals = mapper.totals(resource);
        return ApiResponse.success(new Summary(totals.total(), totals.amount(), totals.nearExpiryCount(), totals.todayLoginCount(),
            counts(mapper.buckets(resource, "status")), counts(mapper.buckets(resource, "type"))));
    }
    private Map<String, Long> counts(java.util.List<ListSummaryMapper.Bucket> rows) {
        return rows.stream().collect(Collectors.toMap(ListSummaryMapper.Bucket::name, ListSummaryMapper.Bucket::count));
    }
}
