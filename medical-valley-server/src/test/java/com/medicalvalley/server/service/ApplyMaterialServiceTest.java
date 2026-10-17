package com.medicalvalley.server.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medicalvalley.server.mapper.ApplyMaterialMapper;
import com.medicalvalley.server.mapper.ApplyQueries.LockedApply;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.settlement.ApplyMaterialItem;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;

class ApplyMaterialServiceTest {

    private final SettlementService settlement = org.mockito.Mockito.mock(SettlementService.class);
    private final ApplyMaterialMapper materials = org.mockito.Mockito.mock(ApplyMaterialMapper.class);
    private final ParkQueryMapper park = org.mockito.Mockito.mock(ParkQueryMapper.class);
    private final ApplyMaterialService service = new ApplyMaterialService(settlement, materials, park);

    @Test
    void uploadLocksAndRechecksApplicationBeforeCountingAndInserting() throws Exception {
        when(settlement.requireApplyVisible("session", 17L)).thenReturn(
            new ApplyItem(17L, "SQ17", "测试企业", "测试", "13800000000", "2026-10-17", "pending", null)
        );
        when(park.lockApply(17L)).thenReturn(new LockedApply("测试企业", null, "pending"));
        when(materials.lockIdsByApplyId(17L)).thenReturn(List.of(1L, 2L, 3L, 4L));
        when(settlement.getCurrentUser("session"))
            .thenReturn(new SettlementAuthUser("test", "测试企业", 23L));
        org.mockito.Mockito.doAnswer(invocation -> {
            Map<String, Object> values = invocation.getArgument(0);
            values.put("id", BigInteger.valueOf(81));
            return 1;
        }).when(materials).insert(anyMap());
        when(materials.findById(81L)).thenReturn(
            new ApplyMaterialItem(81L, 17L, "proof.png", "image/png", 4L, "now")
        );

        ApplyMaterialItem uploaded = service.upload("session", 17L,
            new MockMultipartFile("file", "proof.png", "image/png", new byte[] {1, 2, 3, 4}));

        assertEquals(81L, uploaded.id());
        InOrder order = inOrder(settlement, park, materials);
        order.verify(settlement).requireApplyVisible("session", 17L);
        order.verify(park).lockApply(17L);
        order.verify(materials).lockIdsByApplyId(17L);
        order.verify(settlement).getCurrentUser("session");
        order.verify(materials).insert(anyMap());
        order.verify(materials).findById(81L);
    }

    @Test
    void uploadRejectsStatusChangedBeforeTheApplicationLock() {
        when(settlement.requireApplyVisible("session", 17L)).thenReturn(
            new ApplyItem(17L, "SQ17", "测试企业", "测试", "13800000000", "2026-10-17", "pending", null)
        );
        when(park.lockApply(17L)).thenReturn(new LockedApply("测试企业", null, "approved"));

        assertThrows(IllegalArgumentException.class, () -> service.upload("session", 17L,
            new MockMultipartFile("file", "proof.png", "image/png", new byte[] {1, 2, 3, 4})));

        verify(materials, never()).lockIdsByApplyId(17L);
        verify(materials, never()).insert(anyMap());
    }

    @Test
    void uploadRejectsWhenLockedCountIsAlreadyAtLimit() throws Exception {
        when(settlement.requireApplyVisible("session", 17L)).thenReturn(
            new ApplyItem(17L, "SQ17", "测试企业", "测试", "13800000000", "2026-10-17", "pending", null)
        );
        when(park.lockApply(17L)).thenReturn(new LockedApply("测试企业", null, "pending"));
        when(materials.lockIdsByApplyId(17L)).thenReturn(List.of(1L, 2L, 3L, 4L, 5L));

        var error = assertThrows(IllegalArgumentException.class, () -> service.upload("session", 17L,
            new MockMultipartFile("file", "proof.png", "image/png", new byte[] {1, 2, 3, 4})));

        assertEquals("每份申请最多上传 5 份材料", error.getMessage());
        ArgumentCaptor<Long> applyId = ArgumentCaptor.forClass(Long.class);
        verify(park).lockApply(applyId.capture());
        assertEquals(17L, applyId.getValue());
        verify(materials).lockIdsByApplyId(17L);
        verify(materials, never()).insert(anyMap());
    }
}
