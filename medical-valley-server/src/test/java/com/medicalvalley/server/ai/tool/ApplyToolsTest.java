package com.medicalvalley.server.ai.tool;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 入驻申请起草工具的纯单元测试（不依赖数据库与真实模型）。 */
class ApplyToolsTest {

    private ApplyDraftHolder holder;
    private ApplyTools tools;
    private Map<String, Object> confirmed;

    @BeforeEach void setUp() {
        holder = new ApplyDraftHolder();
        confirmed = null;
        tools = new ApplyTools(holder, payload -> confirmed = payload);
    }

    @Test void missingRequiredFieldsReturnsFollowUpTextWithFieldNames() {
        String result = tools.prepareApplyDraft(null, "  ", "", "生物医药", null, null, null);
        assertTrue(result.contains("信息不全"));
        assertTrue(result.contains("企业名称"));
        assertTrue(result.contains("联系人"));
        assertTrue(result.contains("联系电话"));
        assertNull(holder.get());
        assertNull(confirmed);
    }

    @Test void invalidIndustryAsksUserToPickFromEightCategories() {
        String result = tools.prepareApplyDraft("示例医疗科技有限公司", "张三", "13800000000", "房地产", null, null, null);
        assertTrue(result.contains("房地产"));
        assertTrue(result.contains("八类"));
        assertTrue(result.contains("生物医药"));
        assertTrue(result.contains("其他"));
        assertNull(holder.get());
        assertNull(confirmed);
    }

    @Test void invalidScaleAsksUserToPickFromFourOptions() {
        String result = tools.prepareApplyDraft("示例医疗科技有限公司", "张三", "13800000000", null, "10000人", null, null);
        assertTrue(result.contains("10000人"));
        assertTrue(result.contains("四档"));
        assertTrue(result.contains("50人以下"));
        assertTrue(result.contains("500人以上"));
        assertNull(holder.get());
        assertNull(confirmed);
    }

    @Test void validInputStoresPayloadAndConfirmsConsistentContent() {
        String result = tools.prepareApplyDraft(
            " 示例医疗科技有限公司 ", " 张三", "13800000000", "生物医药", "50人以下", "A栋301", "专注体外诊断试剂研发");
        assertTrue(result.contains("已生成待确认入驻申请表单"));
        assertTrue(result.contains("已生成入驻申请表单，请核对信息并确认后提交"));
        Map<String, Object> payload = holder.get();
        assertNotNull(payload);
        assertSame(payload, confirmed);
        assertEquals("示例医疗科技有限公司", payload.get("enterpriseName"));
        assertEquals("张三", payload.get("contactName"));
        assertEquals("13800000000", payload.get("contactPhone"));
        assertEquals("生物医药", payload.get("industry"));
        assertEquals("50人以下", payload.get("scale"));
        assertEquals("A栋301", payload.get("address"));
        assertEquals("专注体外诊断试剂研发", payload.get("description"));
    }

    @Test void blankOptionalFieldsAreNotIncludedInPayload() {
        String result = tools.prepareApplyDraft("示例医疗科技有限公司", "张三", "13800000000", null, "", "  ", null);
        assertTrue(result.contains("已生成待确认入驻申请表单"));
        Map<String, Object> payload = holder.get();
        assertNotNull(payload);
        assertSame(payload, confirmed);
        assertEquals(3, payload.size());
        assertFalse(payload.containsKey("industry"));
        assertFalse(payload.containsKey("scale"));
        assertFalse(payload.containsKey("address"));
        assertFalse(payload.containsKey("description"));
    }
}
