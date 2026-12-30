-- =============================================================================
-- 11_poliza_electronica_menus_permisos.sql
-- Consolidación idempotente de menús EXTERNO (OIDC) y asignaciones
-- menú-permiso de Póliza Electrónica en IAM (Sprint 03 - Integración D1 + D2).
--
-- Uso en ambientes distintos a LOCAL:
--   SET @POLIZA_BASE_URL = 'https://portal.rassini.com/poliza-electronica';
--   SOURCE 11_poliza_electronica_menus_permisos.sql;
--
-- Restricciones:
--   - 100% idempotente (re-ejecutable sin duplicados).
--   - Sin IDs hardcodeados (resolución por code).
--   - Sin modificaciones a usuarios, contraseñas, MFA ni menús ajenos.
-- =============================================================================

SET NAMES utf8mb4;
SET @POLIZA_BASE_URL = COALESCE(@POLIZA_BASE_URL, 'http://localhost:4206/poliza-electronica');

-- 1. Asegurar aplicación POLIZA_ELECTRONICA (por code)
INSERT INTO applications (code, name, description, active, is_internal)
SELECT 'POLIZA_ELECTRONICA', 'Póliza Electrónica', 'Sistema Corporativo de Póliza Electrónica', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM applications WHERE code = 'POLIZA_ELECTRONICA');

SET @APP_POLIZA_ID = (SELECT id FROM applications WHERE code = 'POLIZA_ELECTRONICA' LIMIT 1);

-- 2. Menú raíz POLIZA_ROOT
INSERT INTO menus (code, label, route, icon, parent_id, order_index, application_id, target_type, external_url, open_in_new_tab, app_type, auth_type)
VALUES ('POLIZA_ROOT', 'Póliza Electrónica', NULL, 'pi pi-file-check', NULL, 20, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/dashboard'), 0, 'INTERNA', 'OIDC')
ON DUPLICATE KEY UPDATE
    label = VALUES(label),
    icon = VALUES(icon),
    order_index = VALUES(order_index),
    application_id = VALUES(application_id),
    target_type = VALUES(target_type),
    external_url = VALUES(external_url),
    app_type = VALUES(app_type),
    auth_type = VALUES(auth_type);

SET @POLIZA_ROOT_ID = (SELECT id FROM menus WHERE code = 'POLIZA_ROOT' LIMIT 1);

-- 3. Submenús de primer nivel bajo POLIZA_ROOT
INSERT INTO menus (code, label, route, icon, parent_id, order_index, application_id, target_type, external_url, open_in_new_tab, app_type, auth_type)
VALUES
('POLIZA_DASHBOARD',         'Tablero',                   NULL,                         'pi pi-home',    @POLIZA_ROOT_ID, 1, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/dashboard'),                  0, 'INTERNA', 'OIDC'),
('POLIZA_BANDEJA',           'Bandeja de tareas',         NULL,                         'pi pi-inbox',   @POLIZA_ROOT_ID, 2, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/bandeja'),                    0, 'INTERNA', 'OIDC'),
('POLIZA_EVALUACION',        'Evaluación de proveedores', '/evaluacion/requisiciones',  'pi pi-users',   @POLIZA_ROOT_ID, 3, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/evaluacion/requisiciones'),   0, 'INTERNA', 'OIDC'),
('POLIZA_PRESUPUESTO',       'Presupuesto y catálogos',   NULL,                         'pi pi-wallet',  @POLIZA_ROOT_ID, 4, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/presupuesto'),                0, 'INTERNA', 'OIDC'),
('POLIZA_AUDITORIA',         'Auditoría',                 NULL,                         'pi pi-history', @POLIZA_ROOT_ID, 5, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/auditoria'),                  0, 'INTERNA', 'OIDC'),
('POLIZA_CAT_CENTROS_COSTO', 'Centros de costos',         '/catalogos/centros-costo',   'pi pi-sitemap', @POLIZA_ROOT_ID, 6, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/catalogos/centros-costo'),    0, 'INTERNA', 'OIDC')
ON DUPLICATE KEY UPDATE
    label = VALUES(label),
    route = VALUES(route),
    icon = VALUES(icon),
    parent_id = VALUES(parent_id),
    order_index = VALUES(order_index),
    application_id = VALUES(application_id),
    target_type = VALUES(target_type),
    external_url = VALUES(external_url),
    app_type = VALUES(app_type),
    auth_type = VALUES(auth_type);

SET @POLIZA_PPTO_ID = (SELECT id FROM menus WHERE code = 'POLIZA_PRESUPUESTO' LIMIT 1);

-- 4. Submenú de segundo nivel bajo POLIZA_PRESUPUESTO
INSERT INTO menus (code, label, route, icon, parent_id, order_index, application_id, target_type, external_url, open_in_new_tab, app_type, auth_type)
VALUES ('POLIZA_PRESUPUESTO_CARGA', 'Carga de presupuesto', '/presupuesto/carga', 'pi pi-upload', @POLIZA_PPTO_ID, 1, @APP_POLIZA_ID, 'EXTERNO', CONCAT(@POLIZA_BASE_URL, '/presupuesto/carga'), 0, 'INTERNA', 'OIDC')
ON DUPLICATE KEY UPDATE
    label = VALUES(label),
    route = VALUES(route),
    icon = VALUES(icon),
    parent_id = VALUES(parent_id),
    order_index = VALUES(order_index),
    application_id = VALUES(application_id),
    target_type = VALUES(target_type),
    external_url = VALUES(external_url),
    app_type = VALUES(app_type),
    auth_type = VALUES(auth_type);

-- 5. Relaciones menú <-> permiso (resueltas por code, solo si el permiso existe)
INSERT IGNORE INTO permission_menu (permission_id, menu_id)
SELECT p.id, m.id
FROM permissions p
JOIN menus m ON (
       (m.code = 'POLIZA_ROOT'              AND p.code = 'POLIZA_ACCESS')
    OR (m.code = 'POLIZA_DASHBOARD'         AND p.code = 'POLIZA_DASHBOARD_VER')
    OR (m.code = 'POLIZA_BANDEJA'           AND p.code = 'POLIZA_BANDEJA_VER')
    OR (m.code = 'POLIZA_EVALUACION'        AND p.code IN ('POLIZA_EV_REQUISICION_CREAR', 'POLIZA_EV_REQUISICION_VER_PROPIAS', 'POLIZA_EV_REQUISICION_VER_CC', 'POLIZA_EV_REQUISICION_VER_TODAS'))
    OR (m.code = 'POLIZA_PRESUPUESTO'       AND p.code IN ('POLIZA_CATALOGOS_ADMIN', 'POLIZA_EV_PARTIDA_SELECCIONAR'))
    OR (m.code = 'POLIZA_PRESUPUESTO_CARGA' AND p.code = 'POLIZA_PRESUPUESTO_CARGAR')
    OR (m.code = 'POLIZA_AUDITORIA'         AND p.code = 'POLIZA_AUDITORIA_VER')
    OR (m.code = 'POLIZA_CAT_CENTROS_COSTO' AND p.code = 'POLIZA_CATALOGO_VER')
);
