package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParkingAssignmentServiceTest {

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void batchAssignmentUpdatesOnlyValidatedSpacesAndEnterpriseSnapshot() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.lockParkingIdsForAssignment(List.of(7L, 8L))).thenReturn(List.of(7L, 8L));
        when(mapper.findEnterpriseNameById(19L)).thenReturn("华源医疗");
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 3L));

        new ParkingService(mapper).updateParkingEnterpriseAssignments(7L, List.of(7L, 8L), 19L);

        verify(mapper).updateParkingEnterprise(List.of(7L, 8L), 19L, "华源医疗");
    }

    @Test
    void nullEnterpriseIdExplicitlyRemovesEnterpriseAssociation() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.lockParkingIdsForAssignment(List.of(7L))).thenReturn(List.of(7L));
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 3L));

        new ParkingService(mapper).updateParkingEnterpriseAssignments(7L, List.of(7L), null);

        verify(mapper).updateParkingEnterprise(List.of(7L), null, null);
    }

    @Test
    void staleOrInvalidSelectionDoesNotWrite() {
        var mapper = mock(ParkQueryMapper.class);
        when(mapper.lockParkingIdsForAssignment(List.of(7L, 8L))).thenReturn(List.of(7L));
        UserContext.setCurrentUser(new AuthUser("园区管理员", "park", 3L));
        var service = new ParkingService(mapper);

        assertThrows(IllegalArgumentException.class,
            () -> service.updateParkingEnterpriseAssignments(7L, List.of(7L, 8L), null));
        assertThrows(IllegalArgumentException.class,
            () -> service.updateParkingEnterpriseAssignments(7L, List.of(7L, 7L), null));
        verify(mapper, never()).updateParkingEnterprise(anyList(), any(), any());
    }

    @Test
    void assignmentRequiresAuthenticatedAssignmentPermission() {
        var mapper = mock(ParkQueryMapper.class);
        UserContext.setCurrentUser(new AuthUser("企业用户", "settlement", 3L));

        assertThrows(SecurityException.class,
            () -> new ParkingService(mapper).updateParkingEnterpriseAssignments(7L, List.of(7L), null));
        verifyNoInteractions(mapper);
    }
}
