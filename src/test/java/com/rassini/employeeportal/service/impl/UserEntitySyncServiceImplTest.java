package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.mapper.GatewayEmployeeMapper;
import com.rassini.employeeportal.repository.RoleRepository;
import com.rassini.employeeportal.repository.UserRepository;
import com.rassini.employeeportal.service.UserEntitySyncService.SyncBatchResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class UserEntitySyncServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private GatewayEmployeeMapper gatewayEmployeeMapper;
    private UserEntitySyncServiceImpl service;
    private RoleEntity defaultPortalRole;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        gatewayEmployeeMapper = new GatewayEmployeeMapper();
        UserRoleServiceImpl userRoleService = new UserRoleServiceImpl(roleRepository);
        service = new UserEntitySyncServiceImpl(userRepository, userRoleService, gatewayEmployeeMapper, passwordEncoder);
        defaultPortalRole = RoleEntity.builder().id(100L).code("DEFAULT_PORTAL").name("Default Portal").build();
        when(roleRepository.findByCode("DEFAULT_PORTAL")).thenReturn(Optional.of(defaultPortalRole));
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$encodedRandomHash");
    }

    @Test
    void syncEmployees_nullOrEmptyReturnsEmptyResult() {
        SyncBatchResult nullRes = service.syncEmployees(null);
        SyncBatchResult emptyRes = service.syncEmployees(List.of());

        assertEquals(0, nullRes.processedRows());
        assertEquals(0, emptyRes.processedRows());
        verifyNoInteractions(userRepository, roleRepository);
    }

    @Test
    void syncEmployees_createsNewAndUpdatesExistingPreservingIamFieldsAndAssigningDefaultRole() {
        RoleEntity adminRole = RoleEntity.builder().id(1L).code("ADMIN").name("Admin").build();

        UserEntity existing = UserEntity.builder()
                .id(10L)
                .username("existing.user")
                .email("existing.user@old.com")
                .passwordHash("$2a$10$originalSecretHash")
                .enabled(true)
                .forcePasswordChange(false)
                .mfaEnabled(true)
                .mfaSecret("enc-secret")
                .roles(new HashSet<>(Set.of(adminRole)))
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

        // Existing user updated without touching IAM security fields, keeps ADMIN and gains DEFAULT_PORTAL
        assertEquals("$2a$10$originalSecretHash", existing.getPasswordHash());
        assertTrue(existing.getMfaEnabled());
        assertEquals("enc-secret", existing.getMfaSecret());
        assertEquals("existing.user@rassini.com", existing.getEmail());
        assertEquals(1001, existing.getClaTrab());
        assertEquals("CARLOS", existing.getNomTrab());
        assertNotNull(existing.getUpdatedAt());
        assertEquals(2, existing.getRoles().size());
        assertTrue(existing.getRoles().contains(adminRole));
        assertTrue(existing.getRoles().contains(defaultPortalRole));

        // Created active user receives DEFAULT_PORTAL
        UserEntity maria = saved.stream().filter(u -> "maria.gomez".equals(u.getUsername())).findFirst().orElseThrow();
        assertEquals("maria.gomez@rassini.com", maria.getEmail());
        assertEquals("$2a$10$encodedRandomHash", maria.getPasswordHash());
        assertTrue(maria.getEnabled());
        assertTrue(maria.getForcePasswordChange());
        assertEquals(1002, maria.getClaTrab());
        assertEquals(Set.of(defaultPortalRole), maria.getRoles());

        // Created inactive user (STATUS_TRAB = B) receives DEFAULT_PORTAL
        UserEntity pedro = saved.stream().filter(u -> "pedro.ruiz".equals(u.getUsername())).findFirst().orElseThrow();
        assertFalse(pedro.getEnabled());
        assertEquals(1003, pedro.getClaTrab());
        assertEquals(Set.of(defaultPortalRole), pedro.getRoles());
    }

    @Test
    void syncEmployees_existingUserAlreadyWithDefaultRoleDoesNotDuplicateAndIsIdempotent() {
        RoleEntity customRole = RoleEntity.builder().id(2L).code("HR_VIEWER").name("HR Viewer").build();
        UserEntity existing = UserEntity.builder()
                .id(15L)
                .username("ana.perez")
                .email("ana.perez@rassini.com")
                .passwordHash("hash")
                .roles(new HashSet<>(Set.of(defaultPortalRole, customRole)))
                .build();

        EmployeeGatewayRecord rec = EmployeeGatewayRecord.builder()
                .rowNumber(1)
                .claTrab(2001)
                .nomTrab("ANA")
                .ctaCorreo("ana.perez@rassini.com")
                .build();

        when(userRepository.findByUsernameIn(any())).thenReturn(List.of(existing));
        when(userRepository.findByEmailIn(any())).thenReturn(List.of(existing));

        // Run twice to confirm idempotency
        service.syncEmployees(List.of(rec));
        service.syncEmployees(List.of(rec));

        assertEquals(2, existing.getRoles().size());
        assertTrue(existing.getRoles().contains(defaultPortalRole));
        assertTrue(existing.getRoles().contains(customRole));
    }

    @Test
    void syncEmployees_missingDefaultPortalRoleThrowsBusinessException() {
        when(roleRepository.findByCode("DEFAULT_PORTAL")).thenReturn(Optional.empty());

        EmployeeGatewayRecord rec = EmployeeGatewayRecord.builder()
                .rowNumber(1)
                .claTrab(3001)
                .ctaCorreo("new.user@rassini.com")
                .build();

        BusinessException ex = assertThrows(BusinessException.class, () -> service.syncEmployees(List.of(rec)));
        assertTrue(ex.getMessage().contains("DEFAULT_PORTAL"));
        verifyNoInteractions(userRepository);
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
                .roles(null)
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
        assertEquals("shared.old@rassini.com", existingConflict.getEmail());
        assertEquals(104, existingConflict.getClaTrab());
        assertEquals(Set.of(defaultPortalRole), existingConflict.getRoles());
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
        UserEntity savedDup = captor.getValue().iterator().next();
        assertEquals("SECOND", savedDup.getNomTrab());
        assertEquals(1, savedDup.getRoles().size());
        assertTrue(savedDup.getRoles().contains(defaultPortalRole));

        reset(userRepository);
        SyncBatchResult allSkipped = service.syncEmployees(List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1).ctaCorreo("bad-email").build()
        ));
        assertEquals(1, allSkipped.skippedCount());
        verify(userRepository, never()).saveAll(any());
    }
}
