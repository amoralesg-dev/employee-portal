package com.rassini.employeeportal.service;

import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;

/**
 * Servicio dedicado a la resolución y asignación de roles sobre {@link UserEntity}.
 */
public interface UserRoleService {

    String DEFAULT_PORTAL_ROLE_CODE = "DEFAULT_PORTAL";

    /**
     * Obtiene el rol por defecto ({@code DEFAULT_PORTAL}) desde el catálogo de roles.
     * Lanza {@link com.rassini.employeeportal.exception.BusinessException} si no existe.
     */
    RoleEntity resolveDefaultPortalRole();

    /**
     * Asegura que el usuario tenga asignado el rol indicado sin duplicar relaciones
     * ni alterar otros roles existentes.
     *
     * @return {@code true} si el rol fue agregado; {@code false} si ya estaba asignado
     */
    boolean ensureRoleAssigned(UserEntity user, RoleEntity role);
}
