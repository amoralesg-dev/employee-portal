package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.client.model.QueryResult;
import com.rassini.employeeportal.client.service.GatewayService;
import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.mapper.GatewayEmployeeMapper;
import com.rassini.employeeportal.service.UserEntitySyncService;
import com.rassini.employeeportal.service.UserSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Implementación de {@link UserSyncService}.
 * <p>
 * Orquesta la sincronización paginada de usuarios desde el Data Gateway (reutilizada tanto por
 * el endpoint REST manual como por el scheduler automático):
 * <ol>
 *   <li>Evita ejecuciones concurrentes superpuestas mediante un bloqueo en memoria.</li>
 *   <li>Solicita páginas secuencialmente desde la página inicial hasta recibir una respuesta
 *       exitosa con lista vacía de registros.</li>
 *   <li>Transforma y persiste cada página individualmente para evitar acumular registros en memoria.</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSyncServiceImpl implements UserSyncService {

    private final GatewayService gatewayService;
    private final GatewayEmployeeMapper gatewayEmployeeMapper;
    private final UserEntitySyncService userEntitySyncService;
    private final AtomicBoolean syncInProgress = new AtomicBoolean(false);

    @Override
    public UserLoadSummaryResponse loadUsersFromGateway(GatewayQueryRequest request) {
        if (!syncInProgress.compareAndSet(false, true)) {
            log.warn("Sincronización de usuarios omitida: ya existe una ejecución en curso (queryCode={})",
                    request.queryCode());
            throw new BusinessException("Ya existe una sincronización de usuarios en ejecución. Intenta nuevamente más tarde.");
        }

        long startNanos = System.nanoTime();
        int startPage = request.page();
        int currentPage = startPage;
        int pagesRetrieved = 0;
        int totalProcessed = 0;
        int totalCreated = 0;
        int totalUpdated = 0;
        int totalSkipped = 0;
        List<String> allSkippedDetails = new ArrayList<>();
        List<List<Object>> previousPageRows = null;
        QueryResult lastQueryResult = null;

        log.info("Iniciando sincronización paginada de usuarios: queryCode={}, startPage={}, pageSize={}",
                request.queryCode(), startPage, request.pageSize());

        try {
            while (true) {
                GatewayQueryRequest pageRequest = new GatewayQueryRequest(
                        request.queryCode(),
                        request.params(),
                        currentPage,
                        request.pageSize()
                );

                QueryResult queryResult = fetchAndValidateGatewayResult(pageRequest);
                lastQueryResult = queryResult;
                List<List<Object>> rows = queryResult.getRows();

                if (rows == null || rows.isEmpty()) {
                    log.info("Fin de paginación alcanzado en página {} (0 registros) para queryCode={}",
                            currentPage, request.queryCode());
                    break;
                }

                if (previousPageRows != null && Objects.equals(previousPageRows, rows)) {
                    log.error("Se detectó repetición exacta de datos entre página {} y página {} para queryCode={}",
                            currentPage - 1, currentPage, request.queryCode());
                    throw new BusinessException(
                            "El Data Gateway devolvió repetidamente los mismos registros en la página " + currentPage);
                }

                List<EmployeeGatewayRecord> employeeRecords = gatewayEmployeeMapper.parseRows(queryResult);
                UserEntitySyncService.SyncBatchResult batchResult = userEntitySyncService.syncEmployees(employeeRecords);

                pagesRetrieved++;
                totalProcessed += batchResult.processedRows();
                totalCreated += batchResult.createdCount();
                totalUpdated += batchResult.updatedCount();
                totalSkipped += batchResult.skippedCount();
                allSkippedDetails.addAll(batchResult.skippedDetails());

                log.info("Página {} procesada (queryCode={}): rows={}, created={}, updated={}, skipped={}",
                        currentPage, request.queryCode(), rows.size(),
                        batchResult.createdCount(), batchResult.updatedCount(), batchResult.skippedCount());

                previousPageRows = rows;
                currentPage++;
            }

            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            log.info("Sincronización paginada completada: queryCode={}, pagesRetrieved={}, processed={}, created={}, updated={}, skipped={}, durationMs={}",
                    request.queryCode(), pagesRetrieved, totalProcessed, totalCreated, totalUpdated, totalSkipped, durationMs);

            return buildSummary(
                    request,
                    lastQueryResult,
                    pagesRetrieved,
                    totalProcessed,
                    totalCreated,
                    totalUpdated,
                    totalSkipped,
                    allSkippedDetails
            );
        } finally {
            syncInProgress.set(false);
        }
    }

    // ─── Helpers privados ────────────────────────────────────────────────────

    private QueryResult fetchAndValidateGatewayResult(GatewayQueryRequest request) {
        QueryResult result = gatewayService.executeQuery(request);
        if (result == null) {
            throw new BusinessException("El Data Gateway no devolvió respuesta para la consulta '" + request.queryCode() + "'");
        }
        if (!result.isSuccess()) {
            String detail = result.getMessage() != null ? result.getMessage() : result.getErrorCode();
            throw new BusinessException("La consulta al Data Gateway falló: " + (detail != null ? detail : "error desconocido"));
        }
        boolean hasRows = result.getRows() != null && !result.getRows().isEmpty();
        boolean missingColumns = result.getColumns() == null || result.getColumns().isEmpty();
        if (hasRows && missingColumns) {
            throw new BusinessException("La respuesta del Data Gateway contiene filas pero no definiciones de columnas");
        }
        return result;
    }

    private UserLoadSummaryResponse buildSummary(
            GatewayQueryRequest request,
            QueryResult lastQueryResult,
            int pagesRetrieved,
            int totalProcessed,
            int totalCreated,
            int totalUpdated,
            int totalSkipped,
            List<String> skippedDetails
    ) {
        return UserLoadSummaryResponse.builder()
                .queryCode(request.queryCode())
                .page(request.page())
                .pageSize(request.pageSize())
                .totalPages(pagesRetrieved)
                .totalGatewayRows(lastQueryResult != null && lastQueryResult.getTotalRows() != null
                        ? lastQueryResult.getTotalRows()
                        : totalProcessed)
                .pagesRetrieved(pagesRetrieved)
                .processedRows(totalProcessed)
                .createdCount(totalCreated)
                .updatedCount(totalUpdated)
                .skippedCount(totalSkipped)
                .skippedDetails(List.copyOf(skippedDetails))
                .build();
    }
}
