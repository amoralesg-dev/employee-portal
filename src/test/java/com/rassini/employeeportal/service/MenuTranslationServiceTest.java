package com.rassini.employeeportal.service;

import com.rassini.employeeportal.entity.MenuTranslationEntity;
import com.rassini.employeeportal.repository.MenuTranslationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuTranslationServiceTest {

    @Mock
    private MenuTranslationRepository repository;

    @InjectMocks
    private MenuTranslationService service;

    @Test
    void normalizaAcceptLanguageCorrectamente() {
        assertEquals("es", service.normalizeLocale(null));
        assertEquals("es", service.normalizeLocale(""));
        assertEquals("es", service.normalizeLocale("es-MX,es;q=0.9"));
        assertEquals("en", service.normalizeLocale("en-US,en;q=0.9"));
        assertEquals("es", service.normalizeLocale("fr-FR"));
    }

    @Test
    void resuelveTraduccionYConservaFallbackALabelOriginal() {
        when(repository.findByMenuIdInAndLocaleIgnoreCase(List.of(1L, 2L), "en"))
                .thenReturn(List.of(MenuTranslationEntity.builder()
                        .id(10L)
                        .menuId(1L)
                        .locale("en")
                        .label("Supplier Evaluation")
                        .build()));

        Map<Long, String> resolved = service.resolveLabels(List.of(1L, 2L), "en-US");
        assertEquals("Supplier Evaluation", service.resolveLabelOrFallback(1L, "Evaluación de proveedores", resolved));
        assertEquals("Menú sin traducción", service.resolveLabelOrFallback(2L, "Menú sin traducción", resolved));
    }
}
