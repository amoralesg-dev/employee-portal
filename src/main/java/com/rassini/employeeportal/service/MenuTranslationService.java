package com.rassini.employeeportal.service;

import com.rassini.employeeportal.entity.MenuTranslationEntity;
import com.rassini.employeeportal.repository.MenuTranslationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Resuelve etiquetas traducidas de menús IAM a partir de menu_translations,
 * conservando iam.menus.label como fallback obligatorio.
 */
@Service
@RequiredArgsConstructor
public class MenuTranslationService {

    private static final Set<String> SUPPORTED_LOCALES = Set.of("es", "en");

    private final MenuTranslationRepository translationRepository;

    public String normalizeLocale(String acceptLanguageHeader) {
        if (acceptLanguageHeader == null || acceptLanguageHeader.isBlank()) {
            return "es";
        }
        String primary = acceptLanguageHeader.split(",")[0].split(";")[0].trim();
        String shortCode = primary.split("[-_]")[0].toLowerCase(Locale.ROOT);
        return SUPPORTED_LOCALES.contains(shortCode) ? shortCode : "es";
    }

    public Map<Long, String> resolveLabels(Collection<Long> menuIds, String acceptLanguageHeader) {
        if (menuIds == null || menuIds.isEmpty()) {
            return Collections.emptyMap();
        }
        String locale = normalizeLocale(acceptLanguageHeader);
        List<MenuTranslationEntity> rows = translationRepository.findByMenuIdInAndLocaleIgnoreCase(menuIds, locale);
        Map<Long, String> result = new HashMap<>();
        for (MenuTranslationEntity row : rows) {
            if (row.getMenuId() != null && row.getLabel() != null && !row.getLabel().isBlank()) {
                result.put(row.getMenuId(), row.getLabel());
            }
        }
        return result;
    }

    public String resolveLabelOrFallback(Long menuId, String fallbackLabel, Map<Long, String> resolvedMap) {
        if (menuId != null && resolvedMap != null && resolvedMap.containsKey(menuId)) {
            return resolvedMap.get(menuId);
        }
        return fallbackLabel;
    }
}
