package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.repository.RoleRepository;
import com.rassini.employeeportal.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashSet;

/**
 * Implementación de {@link UserRoleService}.
 * Encapsula la resolución del rol por defecto y su asignación idempotente a usuarios.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleServiceImpl implements UserRoleService {

    private final RoleRepository roleRepository;

    @Override
    public RoleEntity resolveDefaultPortalRole() {
        return roleRepository.findByCode(DEFAULT_PORTAL_ROLE_CODE)
                .orElseThrow(() -> {
                    log.error("No se encontró el rol por defecto '{}' en la tabla roles", DEFAULT_PORTAL_ROLE_CODE);
                    return new BusinessException(
                            "No existe el rol por defecto '" + DEFAULT_PORTAL_ROLE_CODE + "' en la base de datos");
                });
    }

    @Override
    public boolean ensureRoleAssigned(UserEntity user, RoleEntity role) {
        if (user.getRoles() == null) {
            user.setRoles(new HashSet<>());
        }
        boolean alreadyAssigned = user.getRoles().stream().anyMatch(existing -> isSameRole(existing, role));
        if (alreadyAssigned) {
            return false;
        }
        user.getRoles().add(role);
        return true;
    }

    private boolean isSameRole(RoleEntity existing, RoleEntity target) {
        if (target.getId() != null && target.getId().equals(existing.getId())) {
            return true;
        }
        return target.getCode() != null && target.getCode().equalsIgnoreCase(existing.getCode());
    }
}
