package com.rassini.employeeportal.service;

import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;

/**
 * Servicio orquestador para la carga y sincronización de usuarios desde el Data Gateway.
 */
public interface UserSyncService {

    /**
     * Ejecuta la consulta en el Data Gateway, transforma la respuesta tabular
     * y crea o actualiza los registros correspondientes en la tabla {@code users}.
     */
    UserLoadSummaryResponse loadUsersFromGateway(GatewayQueryRequest request);
}
