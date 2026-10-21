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

/**
 * 提供管理端列表资源的全量统计，并在查询前校验资源白名单和查看权限。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping("/api/list-summary")
public class ListSummaryController {
    private final ListSummaryMapper mapper;
    public ListSummaryController(ListSummaryMapper mapper) { this.mapper = mapper; }
    /** 管理端列表的全量统计结果。 */
    public record Summary(long total, BigDecimal amount, long nearExpiryCount, long todayLoginCount,
                          Map<String, Long> byStatus, Map<String, Long> byType) {}

    /** 汇总指定资源的总数、金额和分类数量，不受列表分页影响。
     * @param resource 受支持的统计资源代码
     * @return 统计结果
     */
    // 显式名称避免路径绑定依赖IDE是否生成MethodParameters；项目仍须启用-parameters。
    @GetMapping("/{resource}")
    @Transactional(readOnly = true)
    public ApiResponse<Summary> summary(@PathVariable("resource") String resource) {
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
