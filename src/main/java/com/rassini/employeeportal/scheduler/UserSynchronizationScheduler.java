package com.rassini.employeeportal.scheduler;

import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.config.UserSyncSchedulerProperties;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;
import com.rassini.employeeportal.service.UserSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Scheduler encargado de ejecutar automáticamente cada hora la sincronización
 * paginada de usuarios desde el Data Gateway reutilizando {@link UserSyncService}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserSynchronizationScheduler {

    private final UserSyncService userSyncService;
    private final UserSyncSchedulerProperties properties;

    /**
     * Ejecuta la sincronización automática de usuarios según la expresión cron configurada
     * en {@code app.user-sync.scheduler.cron} (por defecto cada hora).
     */
    @Scheduled(cron = "${app.user-sync.scheduler.cron:0 */2 * * * *}")
    public void synchronizeUsers() {
        if (!properties.isEnabled()) {
            log.debug("Sincronización programada de usuarios deshabilitada por configuración.");
            return;
        }

        Instant startedAt = Instant.now();
        long startNanos = System.nanoTime();
        GatewayQueryRequest request = new GatewayQueryRequest(
                properties.getQueryCode(),
                null,
                GatewayQueryRequest.DEFAULT_PAGE,
                properties.getPageSize()
        );

        log.info("Iniciando sincronización programada de usuarios: startedAt={}, queryCode={}, pageSize={}",
                startedAt, request.queryCode(), request.pageSize());

        try {
            UserLoadSummaryResponse summary = userSyncService.loadUsersFromGateway(request);
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

            log.info("Sincronización programada finalizada exitosamente: completedAt={}, durationMs={}, pagesRetrieved={}, processed={}, created={}, updated={}, skipped={}",
                    Instant.now(), durationMs, summary.getPagesRetrieved(),
                    summary.getProcessedRows(), summary.getCreatedCount(),
                    summary.getUpdatedCount(), summary.getSkippedCount());
        } catch (Exception ex) {
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            log.error("Error durante la sincronización programada de usuarios: failedAt={}, durationMs={}, queryCode={}, reason={}",
                    Instant.now(), durationMs, request.queryCode(), ex.getMessage(), ex);
        }
    }
}
