package com.rassini.employeeportal.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Propiedades externalizadas para la sincronización programada de usuarios desde el Data Gateway.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.user-sync.scheduler")
public class UserSyncSchedulerProperties {

    /** Habilita o deshabilita la ejecución automática programada. */
    private boolean enabled = true;

    /** Expresión cron de ejecución (por defecto cada hora en punto). */
    private String cron = "0 0 * * * *";

    /** Código de consulta registrado en el Data Gateway. */
    private String queryCode = "FORTIA_EMPLOYEES";

    /** Tamaño de página usado en las ejecuciones automáticas del scheduler. */
    private int pageSize = 100;
}
