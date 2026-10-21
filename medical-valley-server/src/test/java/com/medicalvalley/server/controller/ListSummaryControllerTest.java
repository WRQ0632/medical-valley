package com.medicalvalley.server.controller;

import com.medicalvalley.server.mapper.ListSummaryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ListSummaryControllerTest {
    @AfterEach void clear() { UserContext.clear(); }
    @Test void unauthorizedAndUnknownResourcesNeverQueryDatabase() {
        var mapper = mock(ListSummaryMapper.class);
        var controller = new ListSummaryController(mapper);
        assertThrows(SecurityException.class, () -> controller.summary("contract"));
        UserContext.setCurrentUser(new AuthUser("物业", "property", 1L));
        assertThrows(SecurityException.class, () -> controller.summary("admin"));
        assertThrows(IllegalArgumentException.class, () -> controller.summary("contract;DROP TABLE mv_contract"));
        verifyNoInteractions(mapper);
    }
    @Test void countsAndAmountAreFromAggregateRowsNotPaginatedList() {
        UserContext.setCurrentUser(new AuthUser("管理员", "super", 1L));
        var mapper = mock(ListSummaryMapper.class);
        when(mapper.totals("contract")).thenReturn(new ListSummaryMapper.Totals(620, new BigDecimal("62000"), 20, 0));
        when(mapper.buckets("contract", "status")).thenReturn(List.of(new ListSummaryMapper.Bucket("active", 620)));
        when(mapper.buckets("contract", "type")).thenReturn(List.of(new ListSummaryMapper.Bucket("lease", 620)));
        var data = new ListSummaryController(mapper).summary("contract").data();
        assertEquals(620, data.total()); assertEquals(new BigDecimal("62000"), data.amount());
        assertEquals(620, data.byStatus().get("active")); assertEquals(620, data.byType().get("lease"));
    }
    @Test void sqlIdentifiersAreWhitelistedAndNoticeSummaryCoversAllStatuses() {
        for (String resource : List.of("contract","repair","feedback","admin","apply","notice","space","parking")) {
            assertTrue(ListSummaryMapper.Sql.totals(Map.of("resource", resource)).contains("COUNT(*)"));
            assertTrue(ListSummaryMapper.Sql.buckets(Map.of("resource", resource,"dimension","status")).contains("GROUP BY status"));
            assertDoesNotThrow(() -> ListSummaryMapper.Sql.buckets(Map.of("resource", resource,"dimension","type")));
        }
        assertTrue(ListSummaryMapper.Sql.buckets(Map.of("resource","feedback","dimension","type")).contains("feedback_type"));
        // 管理端公告统计覆盖全部状态（草稿/已下线也计入），列表的发布过滤由 status 参数承担
        assertFalse(ListSummaryMapper.Sql.buckets(Map.of("resource","notice","dimension","type")).contains("published"));
        assertThrows(IllegalArgumentException.class, () -> ListSummaryMapper.Sql.totals(Map.of("resource","mv_admin_user")));
        assertThrows(IllegalArgumentException.class, () -> ListSummaryMapper.Sql.buckets(Map.of("resource","contract","dimension","amount;DROP TABLE")));
    }
}
