package com.rassini.employeeportal.dto;

import lombok.Builder;

import java.time.LocalDateTime;

/**
 * Representación tipada de una fila de empleado devuelta por el Data Gateway (Fortia).
 */
@Builder
public record EmployeeGatewayRecord(
        int rowNumber,
        Integer claTrab,
        String nomTrab,
        String apPaterno,
        String apMaterno,
        String statusTrab,
        String rfc,
        String numImss,
        LocalDateTime fechaIng,
        LocalDateTime fechaBaja,
        LocalDateTime fechaReg,
        String ctaCorreo,
        String lugarNac,
        LocalDateTime fechaNac,
        String nacionalidad,
        String sexo,
        String calle,
        String colonia,
        Integer cp,
        String ciudad,
        String estado,
        String telefono,
        String curp,
        Integer claBanco,
        String ctaBanco,
        String bancoSucursal,
        String bancoPlaza,
        LocalDateTime fechaIniDescinf,
        LocalDateTime fechaIngGrupo,
        LocalDateTime fechaUltCambio
) {
}
