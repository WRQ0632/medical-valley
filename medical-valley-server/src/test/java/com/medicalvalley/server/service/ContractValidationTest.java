package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.contract.ContractUpsertRequest;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContractValidationTest {
    ContractUpsertRequest request(String signing, String expiry) {
        return new ContractUpsertRequest("TEST", 1L, "lease", signing, expiry, "active", 100);
    }
    @Test void createRejectsReversedDatesBeforeWriting() {
        var mapper = mock(ParkQueryMapper.class);
        assertThrows(IllegalArgumentException.class, () -> new ContractService(mapper).createContract(request("2026-10-13", "2026-01-01")));
        verifyNoInteractions(mapper);
    }
    @Test void updateRejectsReversedDatesBeforeWriting() {
        var mapper = mock(ParkQueryMapper.class);
        assertThrows(IllegalArgumentException.class, () -> new ContractService(mapper).updateContract(1L, request("2026-10-13", "2026-01-01")));
        verifyNoInteractions(mapper);
    }
    @Test void invalidCalendarDateIsRejected() {
        var mapper = mock(ParkQueryMapper.class);
        assertThrows(IllegalArgumentException.class, () -> new ContractService(mapper).createContract(request("2026-02-29", "2026-03-01")));
        verifyNoInteractions(mapper);
    }
    @Test void sameDayAndValidLeapDayAreAllowed() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.findEnterpriseNameById(1L)).thenReturn("测试企业");
        var service = new ContractService(mapper);
        assertDoesNotThrow(() -> service.createContract(request("2024-02-29", "2024-02-29")));
        verify(mapper).nextContractId();
    }
}
