package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.dto.response.MenuResponse;
import com.rassini.employeeportal.dto.response.UserAccessContextResponse;
import com.rassini.employeeportal.dto.response.BusinessUnitResponse;
import com.rassini.employeeportal.entity.MenuEntity;
import com.rassini.employeeportal.entity.PermissionEntity;
import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.entity.BusinessUnitEntity;
import com.rassini.employeeportal.exception.ResourceNotFoundException;
import com.rassini.employeeportal.repository.UserRepository;
import com.rassini.employeeportal.repository.BusinessUnitRepository;
import com.rassini.employeeportal.service.AccessContextService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rassini.employeeportal.mapper.BusinessUnitMapper;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementación de {@link AccessContextService}.
 * <p>
 * Consolida el contexto de acceso de un usuario:
 * <ol>
 *   <li>Obtener usuario con sus roles</li>
 *   <li>Consolidar permisos únicos de todos los roles</li>
 *   <li>Consolidar menús únicos de todos los permisos</li>
 *   <li>Construir árbol jerárquico de menús usando {@code parent_id}</li>
 *   <li>Ordenar por {@code order_index}</li>
 * </ol>
 */
@Service
@Transactional(readOnly = true)
@Slf4j
public class AccessContextServiceImpl implements AccessContextService {

    private final UserRepository userRepository;
    private final BusinessUnitRepository businessUnitRepository;
    private final BusinessUnitMapper businessUnitMapper;
    private final com.rassini.employeeportal.service.MenuUrlResolverService menuUrlResolverService;
    private final org.springframework.core.env.Environment environment;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.rassini.employeeportal.service.MenuTranslationService menuTranslationService;

    public AccessContextServiceImpl(UserRepository userRepository, 
                                    BusinessUnitRepository businessUnitRepository,
                                    BusinessUnitMapper businessUnitMapper,
                                    com.rassini.employeeportal.service.MenuUrlResolverService menuUrlResolverService,
                                    org.springframework.core.env.Environment environment) {
        this.userRepository = userRepository;
        this.businessUnitRepository = businessUnitRepository;
        this.businessUnitMapper = businessUnitMapper;
        this.menuUrlResolverService = menuUrlResolverService;
        this.environment = environment;
    }

    @Override
    public UserAccessContextResponse getAccessContext(Long userId) {
        // 1. Obtener usuario
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", "id", userId));

        // 2. Obtener roles (códigos únicos)
        Set<RoleEntity> roles = user.getRoles();
        List<String> roleCodes = roles.stream()
                .map(RoleEntity::getCode)
                .sorted()
                .toList();

        // 3. Consolidar permisos sin duplicados
        Set<PermissionEntity> allPermissions = roles.stream()
                .flatMap(role -> role.getPermissions().stream())
                .collect(Collectors.toSet());

        List<String> permissionCodes = allPermissions.stream()
                .map(PermissionEntity::getCode)
                .sorted()
                .toList();

        log.info("EVIDENCIA - allPermissions: {}", permissionCodes);

        // 4. Consolidar menús sin duplicados
        Set<MenuEntity> allMenus = allPermissions.stream()
                .flatMap(permission -> permission.getMenus().stream())
                .collect(Collectors.toSet());

        log.info("EVIDENCIA - allMenus: {}", allMenus.stream().map(MenuEntity::getCode).toList());

        // 5. Construir árbol usando parent_id y ordenar por order_index
        List<MenuResponse> menuTree = buildMenuTree(allMenus, user);

        log.info("EVIDENCIA - buildMenuTree: {}", menuTree);

        // 6. Consolidar unidades de negocio aplicando las reglas de negocio
        List<BusinessUnitResponse> businessUnits = Collections.emptyList();
        boolean hasAllBUs = user.getHasAllBusinessUnits() != null ? user.getHasAllBusinessUnits() : false;

        if (hasAllBUs) {
            // Usuario Global: Obtener todas las BUs habilitadas
            List<BusinessUnitEntity> allEnabledBUs = businessUnitRepository.findByEnabledTrue();
            businessUnits = businessUnitMapper.toResponseList(allEnabledBUs);
        } else {
            // Usuario Restringido: Obtener solo las asignadas y habilitadas
            if (user.getBusinessUnits() != null) {
                List<BusinessUnitEntity> enabledBUs = user.getBusinessUnits().stream()
                        .filter(bu -> Boolean.TRUE.equals(bu.getEnabled()))
                        .toList();
                businessUnits = businessUnitMapper.toResponseList(enabledBUs);
            }
        }

        return UserAccessContextResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .roles(roleCodes)
                .permissions(permissionCodes)
                .menus(menuTree)
                .businessUnits(businessUnits)
                .hasAllBusinessUnits(hasAllBUs)
                .build();
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Construye un árbol de menús a partir de un conjunto plano de entidades.
     * <p>
     * Incluye padres implícitos para mantener la jerarquía completa,
     * aun si el padre no está directamente asignado a un permiso.
     * Ordena por {@code orderIndex} en cada nivel.
     */
    private List<MenuResponse> buildMenuTree(Set<MenuEntity> menus, UserEntity user) {
        if (menus.isEmpty()) {
            return Collections.emptyList();
        }

        // Recopilar todos los menús y sus ancestros para mantener jerarquía completa
        Map<Long, MenuEntity> menuMap = new LinkedHashMap<>();
        for (MenuEntity menu : menus) {
            menuMap.put(menu.getId(), menu);
            // Incluir ancestros que podrían no estar en el set de permisos
            MenuEntity current = menu.getParent();
            while (current != null && !menuMap.containsKey(current.getId())) {
                menuMap.put(current.getId(), current);
                current = current.getParent();
            }
        }

        // Construir map de hijos agrupados por parentId
        Map<Long, List<MenuEntity>> childrenByParentId = new LinkedHashMap<>();
        List<MenuEntity> roots = new ArrayList<>();

        for (MenuEntity menu : menuMap.values()) {
            if (menu.getParent() == null) {
                roots.add(menu);
            } else {
                childrenByParentId
                        .computeIfAbsent(menu.getParent().getId(), k -> new ArrayList<>())
                        .add(menu);
            }
        }

        // Ordenar raíces y cada grupo de hijos por orderIndex
        Comparator<MenuEntity> byOrderIndex = Comparator
                .comparing(MenuEntity::getOrderIndex, Comparator.nullsLast(Comparator.naturalOrder()));
        roots.sort(byOrderIndex);
        childrenByParentId.values().forEach(list -> list.sort(byOrderIndex));

        // Convertir recursivamente a DTOs
        return roots.stream()
                .map(root -> buildMenuResponseRecursive(root, childrenByParentId, user))
                .toList();
    }

    private MenuResponse buildMenuResponseRecursive(MenuEntity entity, Map<Long, List<MenuEntity>> childrenByParentId, UserEntity user) {
        List<MenuEntity> children = childrenByParentId.getOrDefault(entity.getId(), Collections.emptyList());
        List<MenuResponse> childResponses = children.stream()
                .map(child -> buildMenuResponseRecursive(child, childrenByParentId, user))
                .toList();

        String resolvedUrl = menuUrlResolverService.resolveUrl(entity, user);
        String appCode = entity.getApplication() != null ? entity.getApplication().getCode() : null;
        if ((resolvedUrl == null || resolvedUrl.isBlank()) && appCode != null && entity.getRoute() != null && !entity.getRoute().isBlank()) {
            String baseUrl = environment.getProperty("corporate.navigation.app-base-urls." + appCode);
            if (baseUrl != null && !baseUrl.isBlank()) {
                String cleanBase = baseUrl.replaceAll("/+$", "");
                String cleanRoute = entity.getRoute().startsWith("/") ? entity.getRoute() : "/" + entity.getRoute();
                resolvedUrl = cleanBase + cleanRoute;
            }
        }

        String translatedLabel = resolveTranslatedLabel(entity);
        return MenuResponse.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .label(translatedLabel)
                .route(entity.getRoute())
                .icon(entity.getIcon())
                .orderIndex(entity.getOrderIndex())
                .targetType(entity.getTargetType())
                .externalUrl(entity.getExternalUrl())
                .resolvedUrl(resolvedUrl)
                .openInNewTab(entity.getOpenInNewTab())
                .appType(entity.getAppType())
                .authType(entity.getAuthType())
                .resolvedUrl(resolvedUrl)
                .parentId(entity.getParent() != null ? entity.getParent().getId() : null)
                .applicationId(entity.getApplication() != null ? entity.getApplication().getId() : null)
                .applicationCode(entity.getApplication() != null ? entity.getApplication().getCode() : null)
                .children(childResponses)
                .build();
    }

    private String resolveTranslatedLabel(MenuEntity entity) {
        if (menuTranslationService == null || entity.getId() == null) {
            return entity.getLabel();
        }
        String acceptLanguage = null;
        var attrs = org.springframework.web.context.request.RequestContextHolder.getRequestAttributes();
        if (attrs instanceof org.springframework.web.context.request.ServletRequestAttributes servletAttrs) {
            acceptLanguage = servletAttrs.getRequest().getHeader("Accept-Language");
        }
        Map<Long, String> resolved = menuTranslationService.resolveLabels(List.of(entity.getId()), acceptLanguage);
        return menuTranslationService.resolveLabelOrFallback(entity.getId(), entity.getLabel(), resolved);
    }
}
