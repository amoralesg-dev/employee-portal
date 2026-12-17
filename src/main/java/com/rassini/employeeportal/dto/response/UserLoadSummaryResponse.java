package com.rassini.employeeportal.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * DTO de respuesta con el resumen del proceso de carga/sincronización de usuarios desde el Data Gateway.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserLoadSummaryResponse {

    private String queryCode;
    private Integer page;
    private Integer pageSize;
    private Integer totalPages;
    private Integer totalGatewayRows;
    private int pagesRetrieved;
    private int processedRows;
    private int createdCount;
    private int updatedCount;
    private int skippedCount;
    private List<String> skippedDetails;
}
