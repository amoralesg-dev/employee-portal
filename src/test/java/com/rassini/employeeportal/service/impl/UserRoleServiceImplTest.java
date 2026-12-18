package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

class UserRoleServiceImplTest {

    @Mock
    private RoleRepository roleRepository;

    private UserRoleServiceImpl service;
    private RoleEntity defaultRole;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new UserRoleServiceImpl(roleRepository);
        defaultRole = RoleEntity.builder().id(100L).code("DEFAULT_PORTAL").name("Default Portal").build();
    }

    @Test
    void resolveDefaultPortalRole_returnsRoleWhenPresent() {
        when(roleRepository.findByCode("DEFAULT_PORTAL")).thenReturn(Optional.of(defaultRole));

        RoleEntity resolved = service.resolveDefaultPortalRole();

        assertEquals(100L, resolved.getId());
        assertEquals("DEFAULT_PORTAL", resolved.getCode());
    }

    @Test
    void resolveDefaultPortalRole_throwsBusinessExceptionWhenMissing() {
        when(roleRepository.findByCode("DEFAULT_PORTAL")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.resolveDefaultPortalRole());
        assertTrue(ex.getMessage().contains("DEFAULT_PORTAL"));
    }

    @Test
    void ensureRoleAssigned_addsRoleWhenMissingAndPreservesExistingRoles() {
        RoleEntity adminRole = RoleEntity.builder().id(1L).code("ADMIN").build();
        UserEntity user = UserEntity.builder().username("jdoe").roles(new HashSet<>(Set.of(adminRole))).build();

        assertTrue(service.ensureRoleAssigned(user, defaultRole));
        assertEquals(2, user.getRoles().size());
        assertTrue(user.getRoles().contains(adminRole));
        assertTrue(user.getRoles().contains(defaultRole));
    }

    @Test
    void ensureRoleAssigned_initializesNullRolesSet() {
        UserEntity user = UserEntity.builder().username("jdoe").roles(null).build();

        assertTrue(service.ensureRoleAssigned(user, defaultRole));
        assertEquals(Set.of(defaultRole), user.getRoles());
    }

    @Test
    void ensureRoleAssigned_isIdempotentWhenMatchedByIdOrCode() {
        UserEntity byId = UserEntity.builder().username("u1").roles(new HashSet<>(Set.of(defaultRole))).build();
        assertFalse(service.ensureRoleAssigned(byId, defaultRole));
        assertEquals(1, byId.getRoles().size());

        RoleEntity sameCodeDifferentInstance = RoleEntity.builder().id(null).code("default_portal").build();
        assertFalse(service.ensureRoleAssigned(byId, sameCodeDifferentInstance));
        assertEquals(1, byId.getRoles().size());
    }
}
