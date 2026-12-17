package com.rassini.employeeportal.service;

import com.rassini.employeeportal.dto.EmployeeGatewayRecord;

import java.util.List;

/**
 * Servicio transaccional encargado de consultar y sincronizar registros de empleados
 * contra la entidad {@link com.rassini.employeeportal.entity.UserEntity}.
 */
public interface UserEntitySyncService {

    /**
     * Persiste una lista de registros de empleados en la tabla {@code users}:
     * inserta cuando el {@code username} no existe y actualiza cuando ya existe.
     */
    SyncBatchResult syncEmployees(List<EmployeeGatewayRecord> records);

    /**
     * Resultado consolidado de la sincronización de un lote contra la base de datos.
     */
    record SyncBatchResult(
            int processedRows,
            int createdCount,
            int updatedCount,
            int skippedCount,
            List<String> skippedDetails
    ) {
        public static SyncBatchResult empty() {
            return new SyncBatchResult(0, 0, 0, 0, List.of());
        }
    }
}
