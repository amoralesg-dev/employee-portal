package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.mapper.GatewayEmployeeMapper;
import com.rassini.employeeportal.repository.UserRepository;
import com.rassini.employeeportal.service.UserEntitySyncService.SyncBatchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class UserEntitySyncServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private GatewayEmployeeMapper gatewayEmployeeMapper;
    private UserEntitySyncServiceImpl service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        gatewayEmployeeMapper = new GatewayEmployeeMapper();
        service = new UserEntitySyncServiceImpl(userRepository, gatewayEmployeeMapper, passwordEncoder);
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$encodedRandomHash");
    }

    @Test
    void syncEmployees_nullOrEmptyReturnsEmptyResult() {
        SyncBatchResult nullRes = service.syncEmployees(null);
        SyncBatchResult emptyRes = service.syncEmployees(List.of());

        assertEquals(0, nullRes.processedRows());
        assertEquals(0, emptyRes.processedRows());
        verifyNoInteractions(userRepository);
    }

    @Test
    void syncEmployees_createsNewAndUpdatesExistingPreservingIamFields() {
        UserEntity existing = UserEntity.builder()
                .id(10L)
                .username("existing.user")
                .email("existing.user@old.com")
                .passwordHash("$2a$10$originalSecretHash")
                .enabled(true)
                .forcePasswordChange(false)
                .mfaEnabled(true)
                .mfaSecret("enc-secret")
                .build();

        EmployeeGatewayRecord updateRec = EmployeeGatewayRecord.builder()
                .rowNumber(1)
                .claTrab(1001)
                .nomTrab("CARLOS")
                .apPaterno("LOPEZ")
                .statusTrab("A")
                .ctaCorreo("Existing.User@rassini.com")
                .build();

        EmployeeGatewayRecord createActiveRec = EmployeeGatewayRecord.builder()
                .rowNumber(2)
                .claTrab(1002)
                .nomTrab("MARIA")
                .apPaterno("GOMEZ")
                .statusTrab("A")
                .ctaCorreo("maria.gomez@rassini.com")
                .build();

        EmployeeGatewayRecord createInactiveRec = EmployeeGatewayRecord.builder()
                .rowNumber(3)
                .claTrab(1003)
                .nomTrab("PEDRO")
                .statusTrab("B")
                .ctaCorreo("pedro.ruiz@rassini.com")
                .build();

        when(userRepository.findByUsernameIn(any())).thenReturn(List.of(existing));
        when(userRepository.findByEmailIn(any())).thenReturn(List.of(existing));

        SyncBatchResult result = service.syncEmployees(List.of(updateRec, createActiveRec, createInactiveRec));

        assertEquals(3, result.processedRows());
        assertEquals(2, result.createdCount());
        assertEquals(1, result.updatedCount());
        assertEquals(0, result.skippedCount());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UserEntity>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(userRepository).saveAll(captor.capture());

        List<UserEntity> saved = List.copyOf(captor.getValue());
        assertEquals(3, saved.size());

        // Existing user updated without touching IAM security fields
        assertEquals("$2a$10$originalSecretHash", existing.getPasswordHash());
        assertTrue(existing.getMfaEnabled());
        assertEquals("enc-secret", existing.getMfaSecret());
        assertEquals("existing.user@rassini.com", existing.getEmail());
        assertEquals(1001, existing.getClaTrab());
        assertEquals("CARLOS", existing.getNomTrab());
        assertNotNull(existing.getUpdatedAt());

        // Created active user
        UserEntity maria = saved.stream().filter(u -> "maria.gomez".equals(u.getUsername())).findFirst().orElseThrow();
        assertEquals("maria.gomez@rassini.com", maria.getEmail());
        assertEquals("$2a$10$encodedRandomHash", maria.getPasswordHash());
        assertTrue(maria.getEnabled());
        assertTrue(maria.getForcePasswordChange());
        assertEquals(1002, maria.getClaTrab());

        // Created inactive user (STATUS_TRAB = B)
        UserEntity pedro = saved.stream().filter(u -> "pedro.ruiz".equals(u.getUsername())).findFirst().orElseThrow();
        assertFalse(pedro.getEnabled());
        assertEquals(1003, pedro.getClaTrab());
    }

    @Test
    void syncEmployees_skipsInvalidCorreoMissingClaTrabAndDuplicateEmailOwnedByOtherUser() {
        UserEntity otherOwner = UserEntity.builder()
                .id(20L)
                .username("admin")
                .email("shared@rassini.com")
                .passwordHash("hash")
                .build();

        UserEntity existingConflict = UserEntity.builder()
                .id(21L)
                .username("shared")
                .email("shared.old@rassini.com")
                .passwordHash("hash2")
                .build();

        EmployeeGatewayRecord noCorreo = EmployeeGatewayRecord.builder()
                .rowNumber(1).claTrab(101).ctaCorreo(null).build();
        EmployeeGatewayRecord noClaTrab = EmployeeGatewayRecord.builder()
                .rowNumber(2).claTrab(null).ctaCorreo("nocla@rassini.com").build();
        EmployeeGatewayRecord emailTakenByOtherForNewUser = EmployeeGatewayRecord.builder()
                .rowNumber(3).claTrab(103).ctaCorreo("other@rassini.com").build();
        EmployeeGatewayRecord existingEmailCollision = EmployeeGatewayRecord.builder()
                .rowNumber(4).claTrab(104).nomTrab("SHARED").ctaCorreo("shared@rassini.com").build();

        UserEntity otherEmailOwner = UserEntity.builder()
                .id(22L)
                .username("different")
                .email("other@rassini.com")
                .passwordHash("hash3")
                .build();

        when(userRepository.findByUsernameIn(any())).thenReturn(List.of(existingConflict));
        when(userRepository.findByEmailIn(any())).thenReturn(List.of(otherOwner, otherEmailOwner));

        SyncBatchResult result = service.syncEmployees(List.of(
                noCorreo, noClaTrab, emailTakenByOtherForNewUser, existingEmailCollision
        ));

        assertEquals(4, result.processedRows());
        assertEquals(0, result.createdCount());
        assertEquals(1, result.updatedCount());
        assertEquals(3, result.skippedCount());
        assertEquals(3, result.skippedDetails().size());
        // Keeps previous email when target email belongs to another user
        assertEquals("shared.old@rassini.com", existingConflict.getEmail());
        assertEquals(104, existingConflict.getClaTrab());
        verify(userRepository).saveAll(any());
    }

    @Test
    void syncEmployees_handlesDuplicateUsernameWithinSameBatchAndNoSavesWhenAllSkipped() {
        EmployeeGatewayRecord first = EmployeeGatewayRecord.builder()
                .rowNumber(1).claTrab(500).nomTrab("FIRST").statusTrab(null).ctaCorreo("dup@rassini.com").build();
        EmployeeGatewayRecord second = EmployeeGatewayRecord.builder()
                .rowNumber(2).claTrab(501).nomTrab("SECOND").statusTrab("A").ctaCorreo("DUP@rassini.com").build();

        when(userRepository.findByUsernameIn(Set.of("dup"))).thenReturn(List.of());
        when(userRepository.findByEmailIn(Set.of("dup@rassini.com"))).thenReturn(List.of());

        SyncBatchResult dupResult = service.syncEmployees(List.of(first, second));
        assertEquals(1, dupResult.createdCount());
        assertEquals(1, dupResult.updatedCount());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UserEntity>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(userRepository).saveAll(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("SECOND", captor.getValue().iterator().next().getNomTrab());

        reset(userRepository);
        SyncBatchResult allSkipped = service.syncEmployees(List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1).ctaCorreo("bad-email").build()
        ));
        assertEquals(1, allSkipped.skippedCount());
        verify(userRepository, never()).saveAll(any());
    }
}
