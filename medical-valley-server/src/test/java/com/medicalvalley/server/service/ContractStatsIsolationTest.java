package com.medicalvalley.server.service;

import com.medicalvalley.server.ai.tool.ParkStatsTools;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

/** 合同统计 SQL 的隔离数据库测试：仅显式启用隔离数据库时运行，实际验证 MyBatis SQL 与参数边界纠正。 */
@SpringBootTest(properties = "app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named = "ISOLATION_DB_TEST", matches = "true")
@Transactional
class ContractStatsIsolationTest {

    @Autowired ContractService contracts;
    @Autowired DashboardService dashboard;
    @Autowired RepairService repairs;
    @Autowired FeedbackService feedbacks;
    @Autowired EnterpriseService enterprises;
    @Autowired ParkQueryMapper mapper;
    @Autowired JdbcTemplate jdbc;

    private ParkStatsTools tools;
    private String prefix;

    @BeforeEach void setUp() {
        UserContext.setCurrentUser(new AuthUser("测试管理员", "super", 6L));
        tools = new ParkStatsTools(dashboard, contracts, repairs, feedbacks, enterprises, null);
        prefix = "CST" + UUID.randomUUID().toString().substring(0, 8);
        // 合同表无下游外键引用；事务内清空、结束后回滚，保证统计结果只受本用例数据影响
        jdbc.update("DELETE FROM mv_contract");
    }

    @AfterEach void tearDown() { UserContext.clear(); }

    private long contract(String signingDate, String expireDate, String status, int amount) {
        long id = mapper.nextContractId();
        jdbc.update("INSERT INTO mv_contract (id,contract_no,enterprise_id,enterprise_name,contract_type,signing_date,expire_date,status,amount)"
            + " VALUES (?,?,NULL,'测试企业','lease',?,?,?,?)", id, prefix + id, signingDate, expireDate, status, amount);
        return id;
    }

    private String expireIn(int days) { return LocalDate.now().plusDays(days).toString(); }

    @Test void expiringContractsFilterRangeAndStatusOrderedByExpireDate() {
        long in5 = contract("2026-01-01", expireIn(5), "active", 100);
        long in20 = contract("2026-01-01", expireIn(20), "expiring", 200);
        contract("2026-01-01", expireIn(10), "expired", 300);  // 已过期不计入
        contract("2026-01-01", expireIn(40), "active", 400);   // 超出 30 天窗口
        contract("2026-01-01", expireIn(-1), "active", 500);   // 到期日已过
        var page = contracts.listExpiringContracts(30, 10);
        assertEquals(2, page.total());
        assertEquals(2, page.records().size());
        assertEquals(in5, page.records().get(0).id());
        assertEquals(in20, page.records().get(1).id());
        assertEquals(2, mapper.countExpiringContractsWithin(30));
    }

    @Test void expiringContractsLimitTruncatesListButKeepsTotal() {
        long first = contract("2026-01-01", expireIn(3), "active", 100);
        long second = contract("2026-01-01", expireIn(6), "active", 100);
        contract("2026-01-01", expireIn(9), "active", 100);
        var page = contracts.listExpiringContracts(30, 2);
        assertEquals(3, page.total());
        assertEquals(2, page.records().size());
        assertEquals(first, page.records().get(0).id());
        assertEquals(second, page.records().get(1).id());
    }

    @Test void amountTrendReturnsZeroFilledMonthlySeriesWithExactSums() {
        YearMonth now = YearMonth.now();
        contract(now.atDay(10).toString(), "2099-01-01", "active", 100);
        contract(now.minusMonths(2).atDay(5).toString(), "2099-01-01", "active", 200);
        contract(now.minusMonths(2).atDay(20).toString(), "2099-01-01", "expired", 300);
        contract(now.minusMonths(5).atDay(5).toString(), "2099-01-01", "active", 400); // 超出 4 个月窗口
        var trend = contracts.getAmountTrend(4);
        assertEquals(4, trend.months().size());
        assertEquals(4, trend.amounts().size());
        for (int i = 0; i < 4; i++) {
            assertEquals(now.minusMonths(3 - i).toString(), trend.months().get(i));
            assertTrue(trend.months().get(i).matches("\\d{4}-\\d{2}"));
        }
        assertEquals(List.of(0L, 500L, 0L, 100L), trend.amounts());
    }

    @Test void outOfRangeDaysAreCorrectedToDefaultThirtyAndCap365() {
        String nearNo = prefix + contract("2026-01-01", expireIn(10), "active", 100);
        String farNo = prefix + contract("2026-01-01", expireIn(300), "active", 100);
        // days<=0 纠正为默认 30 天：300 天后到期的合同不应出现
        String zero = tools.listExpiringContracts(0);
        assertTrue(zero.contains("未来 30 天"));
        assertTrue(zero.contains(nearNo + "，"));
        assertFalse(zero.contains(farNo + "，"));
        String negative = tools.listExpiringContracts(-7);
        assertTrue(negative.contains("未来 30 天"));
        assertTrue(negative.contains(nearNo + "，"));
        assertFalse(negative.contains(farNo + "，"));
        // 超大天数截断到 365：300 天后到期的合同应出现
        String capped = tools.listExpiringContracts(99999);
        assertTrue(capped.contains("未来 365 天"));
        assertTrue(capped.contains(nearNo + "，"));
        assertTrue(capped.contains(farNo + "，"));
    }
}
