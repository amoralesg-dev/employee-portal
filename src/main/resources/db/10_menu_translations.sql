-- 10_menu_translations.sql
-- Internacionalización centralizada de menús IAM (Bloque G — OBS-54)
-- Conserva iam.menus.label como fallback obligatorio.

CREATE TABLE IF NOT EXISTS menu_translations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_id BIGINT NOT NULL,
    locale VARCHAR(10) NOT NULL,
    label VARCHAR(150) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_menu_translations_menu_locale UNIQUE (menu_id, locale),
    CONSTRAINT fk_menu_translations_menu FOREIGN KEY (menu_id) REFERENCES menus(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Traducciones base en español e inglés para Póliza Electrónica y Workflows corporativos
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Póliza Electrónica' FROM menus WHERE code = 'POLIZA_ROOT';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Electronic Policy' FROM menus WHERE code = 'POLIZA_ROOT';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Tablero' FROM menus WHERE code = 'POLIZA_DASHBOARD';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Dashboard' FROM menus WHERE code = 'POLIZA_DASHBOARD';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Evaluación de proveedores' FROM menus WHERE code = 'POLIZA_EVALUACION';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Supplier Evaluation' FROM menus WHERE code = 'POLIZA_EVALUACION';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Bandeja de tareas' FROM menus WHERE code = 'POLIZA_BANDEJA';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Task Inbox' FROM menus WHERE code = 'POLIZA_BANDEJA';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Presupuesto y catálogos' FROM menus WHERE code = 'POLIZA_PRESUPUESTO';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Budget & Catalogs' FROM menus WHERE code = 'POLIZA_PRESUPUESTO';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Carga de presupuesto mensual' FROM menus WHERE code = 'POLIZA_PRESUPUESTO_CARGA';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Monthly Budget Upload' FROM menus WHERE code = 'POLIZA_PRESUPUESTO_CARGA';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Flujos y aprobaciones' FROM menus WHERE code = 'WORKFLOWS_ROOT';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'Workflows & Approvals' FROM menus WHERE code = 'WORKFLOWS_ROOT';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Mis aprobaciones' FROM menus WHERE code = 'WORKFLOWS_MIS_APROBACIONES';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'My Approvals' FROM menus WHERE code = 'WORKFLOWS_MIS_APROBACIONES';

INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'es', 'Mis delegaciones' FROM menus WHERE code = 'WORKFLOWS_MIS_SUPLENCIAS';
INSERT IGNORE INTO menu_translations (menu_id, locale, label)
SELECT id, 'en', 'My Delegations' FROM menus WHERE code = 'WORKFLOWS_MIS_SUPLENCIAS';
