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
    @Autowired JdbcTemplate jdbc;
    @Autowired ContractService contracts;
    @Autowired RepairService repairs;
    @Autowired ListSummaryMapper summary;
    @Autowired SettlementService settlement;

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
    @Test void enterpriseCountsUseTheSameVerifiedAndOwnerScopeAsListsBeyond500() {
        String account="pagination_"+UUID.randomUUID().toString().replace("-", "");
        var user=settlement.register(new com.medicalvalley.server.modules.settlement.SettlementRegisterRequest(
            account,"Test123456","隔离分页测试","测试","13800000000"));
        long owner=user.user().enterpriseUserId();
        long base=3_000_000_000L+Math.abs(UUID.randomUUID().getMostSignificantBits()%100_000_000L);
        for(int i=1;i<=620;i++) jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id) VALUES(?,?,'water','测试','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?)",base+i,account.substring(0,20)+i,owner);
        jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id,enterprise_id) VALUES(?,?,'water','已关联记录','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?,?)",base+621,account.substring(0,20)+"linked",owner,1);
        var other=settlement.register(new com.medicalvalley.server.modules.settlement.SettlementRegisterRequest(
            "other_"+UUID.randomUUID().toString().replace("-", ""),"Test123456","隔离分页测试","测试","13800000000"));
        jdbc.update("INSERT INTO mv_repair_order(id,repair_no,repair_type,content,reporter,phone,submit_time,status,progress,owner_user_id) VALUES(?,?,'water','他人提交','测试','13800000000',CURRENT_TIMESTAMP,'pending',0,?)",base+622,account.substring(0,20)+"other",other.user().enterpriseUserId());
        assertEquals(1,settlement.statusCounts(other.token(),"repair").get("pending"));
        assertEquals(620,settlement.statusCounts(user.token(),"repair").get("pending"));
        assertEquals(620,settlement.listRepairs(user.token(),51,10).total());
        assertEquals(10,settlement.listRepairs(user.token(),51,10).records().size());
        assertTrue(settlement.statusCounts(user.token(),"contract").isEmpty());
        assertThrows(IllegalArgumentException.class,()->settlement.statusCounts(user.token(),"admin"));
    }
}
