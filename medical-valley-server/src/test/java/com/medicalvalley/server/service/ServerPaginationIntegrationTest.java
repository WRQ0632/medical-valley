package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ListSummaryMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties="app.ai.enabled=false")
@EnabledIfEnvironmentVariable(named="PAGINATION_DB_TEST", matches="true")
@Transactional
class ServerPaginationIntegrationTest {
    @Autowired com.medicalvalley.server.security.PasswordHasher fixtureHasher;
    @Autowired com.medicalvalley.server.service.session.SessionService fixtureSessions;
    // 测试框架已有回滚事务：仅种子构造绕过准入代理，真实认证入口由独立事务并发测试覆盖。
    SettlementAuthService fixtureAuth() { return new SettlementAuthService(fixtureMapper, fixtureHasher, fixtureSessions); }

    @Autowired JdbcTemplate jdbc;
    @Autowired ContractService contracts;
    @Autowired RepairService repairs;
    @Autowired ListSummaryMapper summary;
    @Autowired SettlementService settlement;
    @Autowired com.medicalvalley.server.mapper.ParkQueryMapper fixtureMapper;
    @Autowired NoticeService notices;
    @Autowired DashboardService dashboard;
    @Autowired ParkingService parking;
    @Autowired org.mybatis.spring.SqlSessionTemplate sqlSession;

    @Test void noticeSearchFindsOlderRowsBeyondFirst500AndCountsOnlyMatches() {
        jdbc.update("DELETE FROM mv_notice");
        for (int i = 1; i <= 501; i++) {
            jdbc.update("INSERT INTO mv_notice(id,title,notice_type,content,status,publish_time,publish_date,publisher,views) VALUES(?,?,'park',?,'published',NOW(),CURRENT_DATE,'测试',0)",
                i, i == 1 ? "较旧的搜索目标" : "普通公告", i == 2 ? "正文也有搜索目标" : "普通正文");
        }
        var page = notices.listNotices(null, "搜索目标", null, 1, 5);
        assertEquals(2, page.total());
        assertEquals(List.of(2L, 1L), page.records().stream().map(item -> item.id()).toList());
        assertEquals(0, notices.listNotices(null, "%' OR 1=1 --", null, 1, 5).total());
        assertEquals(501, notices.listNotices(null, 1, 5).total());
        assertEquals(2, notices.listNotices(null, "搜索目标", null, 2, 5).total());
        assertTrue(notices.listNotices(null, "搜索目标", null, 2, 5).records().isEmpty());
        jdbc.update("UPDATE mv_notice SET status='draft' WHERE id=1");
        sqlSession.clearCache(); // 直接 JDBC 更新不会触发 MyBatis 会话缓存失效。
        assertEquals(1, notices.listNotices(null, "搜索目标", null, 1, 5).total());
        // 管理端状态筛选：all 可见草稿，draft 精确过滤，缺省仍只返回已发布
        assertEquals(2, notices.listNotices(null, "搜索目标", "all", 1, 5).total());
        assertEquals(1, notices.listNotices(null, "搜索目标", "draft", 1, 5).total());
        assertEquals(List.of(1L), notices.listNotices(null, "搜索目标", "draft", 1, 5).records().stream().map(item -> item.id()).toList());
        assertEquals(501, notices.listNotices(null, null, "all", 1, 5).total());
        jdbc.update("UPDATE mv_notice SET publish_date=DATE_SUB(CURRENT_DATE,INTERVAL 2 MONTH) WHERE id=2");
        sqlSession.clearCache();
        assertEquals(0, notices.listNotices("month", "搜索目标", null, 1, 5).total());
        assertEquals(1, notices.listNotices("older", "搜索目标", null, 1, 5).total());
    }

    @Test void dashboardAlignsSparseMonthsAndExcludesOutsideDates() {
        // 保留外键关联记录，仅将日期移出图表统计窗口。
        var current = java.time.YearMonth.now();
        jdbc.update("UPDATE mv_enterprise SET entry_date=?", current.minusMonths(7).atDay(1));
        jdbc.update("DELETE FROM mv_contract");
        var first = current.minusMonths(5).atDay(1);
        var last = current.atEndOfMonth();
        var outside = current.minusMonths(6).atEndOfMonth();
        var future = current.plusMonths(1).atDay(1);
        var dates = List.of(first, last, outside, future);
        for (int i = 0; i < dates.size(); i++) {
            long id = 2_000_000_000L + i;
            jdbc.update("INSERT INTO mv_enterprise(id,name,industry,scale_label,scale_value,contact_name,contact_phone,status,entry_date) VALUES(?,?,'其他','50人以下',1,'测试','13800000000','active',?)", id, "月份测试" + i, dates.get(i));
            jdbc.update("INSERT INTO mv_contract(id,contract_no,enterprise_id,enterprise_name,contract_type,signing_date,expire_date,status,amount) VALUES(?,?,?,?,'lease',?,?,'active',100)", id, "MONTH" + i, id, "月份测试" + i, dates.get(i), future);
        }
        var result = dashboard.getChartData();
        assertEquals(java.util.stream.IntStream.range(0, 6).mapToObj(i -> current.minusMonths(5-i).toString()).toList(), result.months());
        assertArrayEquals(new int[]{1,0,0,0,0,1}, result.enterpriseGrowthData());
        // 合同签订趋势为原始数量（不再按窗口最大值归一化为“使用率”）
        assertArrayEquals(new int[]{1,0,0,0,0,1}, result.contractTrendData());
        jdbc.update("DELETE FROM mv_contract");
        jdbc.update("UPDATE mv_enterprise SET entry_date=?", outside);
        sqlSession.clearCache();
        var empty = dashboard.getChartData();
        assertEquals(6, empty.months().size());
        assertArrayEquals(new int[6], empty.enterpriseGrowthData());
        assertArrayEquals(new int[6], empty.contractTrendData());
    }

    @Test void allResourceAggregatesUseActualSchemaAndEmptyResultsAreZero() {
        for (var resource : List.of("contract","repair","feedback","admin","apply","notice","space","parking")) {
            var totals=summary.totals(resource);
            assertNotNull(totals); assertTrue(totals.total() >= 0);
            assertEquals(totals.total(), summary.buckets(resource,"status").stream().mapToLong(ListSummaryMapper.Bucket::count).sum());
            assertEquals(totals.total(), summary.buckets(resource,"type").stream().mapToLong(ListSummaryMapper.Bucket::count).sum());
        }
        jdbc.update("DELETE FROM mv_contract");
        assertEquals(0, summary.totals("contract").amount().intValueExact());
        assertEquals(0, summary.totals("contract").nearExpiryCount());
    }
    @Test void moreThan500ContractsRemainSearchableAndAggregatesIncludeAllRows() {
        var before=summary.totals("contract");
        long base=1_000_000_000L+Math.abs(UUID.randomUUID().getMostSignificantBits()%100_000_000L);
        String prefix="pg"+UUID.randomUUID().toString().substring(0,8);
        jdbc.update("INSERT INTO mv_enterprise(id,name,industry,scale_label,scale_value,contact_name,contact_phone,status,entry_date) VALUES(?,?,'其他','50人以下',1,'测试','13800000000','active',CURRENT_DATE)",base,prefix);
        for(int i=1;i<=620;i++) jdbc.update("INSERT INTO mv_contract(id,contract_no,enterprise_id,enterprise_name,contract_type,signing_date,expire_date,status,amount) VALUES(?,?,?,?,'lease',CURRENT_DATE,DATE_ADD(CURRENT_DATE,INTERVAL 1 DAY),'active',100)",base+i,prefix+i,base,prefix);
        var page=contracts.listContracts(prefix,null,null,51,10);
        assertEquals(620,page.total()); assertEquals(10,page.records().size());
        assertEquals(prefix+120,page.records().getFirst().contractNo()); // 同日期时 ID 倒序。
        assertEquals(1,contracts.listContracts(prefix+606,null,null,1,10).total());
        var after=summary.totals("contract");
        assertEquals(before.total()+620,after.total());
        assertEquals(before.amount().intValueExact()+62000,after.amount().intValueExact());
        assertEquals(before.nearExpiryCount()+620,after.nearExpiryCount());
    }
    @Test void repairRemoteFiltersAndPageCountsAreConsistentBeyond500() {
        long base=2_000_000_000L+Math.abs(UUID.randomUUID().getMostSignificantBits()%100_000_000L);
        String prefix="pg"+UUID.randomUUID().toString().substring(0,8);
        for(int i=1;i<=620;i++) jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress) VALUES(?,?,'water',?,'测试','13800000000',CURRENT_TIMESTAMP,'pending',0)",base+i,prefix+i,prefix);
        var page=repairs.listRepairs(prefix,"pending","water",51,10);
        assertEquals(620,page.total()); assertEquals(10,page.records().size());
        assertEquals(1,repairs.listRepairs(prefix+606,"pending","water",1,10).total());
        assertEquals(0,repairs.listRepairs(prefix,"completed","water",1,10).total());
    }
    @Test void parkingUpdateKeepsEnterpriseAssociationWhenEnterpriseIdRoundTrips() {
        long enterpriseId = 4_000_000_000L + Math.abs(UUID.randomUUID().getMostSignificantBits() % 100_000_000L);
        jdbc.update("INSERT INTO mv_enterprise(id,name,industry,scale_label,scale_value,contact_name,contact_phone,status,entry_date) VALUES(?,?,'其他','50人以下',1,'测试','13800000000','active',CURRENT_DATE)",
            enterpriseId, "车位关联企业" + enterpriseId % 1000);
        String spaceNo = "P" + UUID.randomUUID().toString().substring(0, 8);
        var created = parking.createParking(new com.medicalvalley.server.modules.parking.ParkingUpsertRequest(
            spaceNo, "A区-1层-001", "A", null, enterpriseId, null, "occupied"));
        assertEquals(enterpriseId, created.enterpriseId());
        // 编辑表单回传当前 enterpriseId：仅修改位置，企业关联必须保持
        var updated = parking.updateParking(created.id(), new com.medicalvalley.server.modules.parking.ParkingUpsertRequest(
            spaceNo, "A区-2层-002", "A", null, created.enterpriseId(), null, "occupied"));
        assertEquals(enterpriseId, updated.enterpriseId());
        assertEquals("车位关联企业" + enterpriseId % 1000, updated.enterprise());
        // 列表查询同样返回 enterpriseId，供编辑表单回填
        assertEquals(enterpriseId, parking.listParking("A", spaceNo, 1, 5).records().getFirst().enterpriseId());
        // 显式传 null 仍然是解除关联
        var cleared = parking.updateParking(created.id(), new com.medicalvalley.server.modules.parking.ParkingUpsertRequest(
            spaceNo, "A区-2层-002", "A", null, null, null, "idle"));
        assertNull(cleared.enterpriseId());
    }

    @Test void enterpriseCountsUseTheSameVerifiedAndOwnerScopeAsListsBeyond500() {
        String account="pagination_"+UUID.randomUUID().toString().replace("-", "");
        var user=fixtureAuth().register(new com.medicalvalley.server.modules.settlement.SettlementRegisterRequest(
            account,"Test123456-Strong","隔离分页测试","测试","13800000000"));
        long owner=user.user().enterpriseUserId();
        long base=3_000_000_000L+Math.abs(UUID.randomUUID().getMostSignificantBits()%100_000_000L);
        for(int i=1;i<=620;i++) jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id) VALUES(?,?,'water','测试','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?)",base+i,account.substring(0,20)+i,owner);
        jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id,enterprise_id) VALUES(?,?,'water','已关联记录','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?,?)",base+621,account.substring(0,20)+"linked",owner,1);
        var other=fixtureAuth().register(new com.medicalvalley.server.modules.settlement.SettlementRegisterRequest(
            "other_"+UUID.randomUUID().toString().replace("-", ""),"Test123456-Strong","隔离分页测试","测试","13800000000"));
        jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id) VALUES(?,?,'water','他人提交','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?)",base+622,account.substring(0,20)+"other",other.user().enterpriseUserId());
        assertEquals(1,settlement.statusCounts(other.token(),"repair").get("pending"));
        assertEquals(620,settlement.statusCounts(user.token(),"repair").get("pending"));
        assertEquals(620,settlement.listRepairs(user.token(),51,10).total());
        assertEquals(10,settlement.listRepairs(user.token(),51,10).records().size());
        assertTrue(settlement.statusCounts(user.token(),"contract").isEmpty());
        assertThrows(IllegalArgumentException.class,()->settlement.statusCounts(user.token(),"admin"));
    }
}
