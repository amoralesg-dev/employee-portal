package com.rassini.employeeportal.mapper;

import com.rassini.employeeportal.client.model.ColumnInfo;
import com.rassini.employeeportal.client.model.QueryResult;
import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.entity.UserEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GatewayEmployeeMapperTest {

    private final GatewayEmployeeMapper mapper = new GatewayEmployeeMapper();

    @Test
    void parseRows_mapsAll29ColumnsAndTrimsCharPadding() {
        List<ColumnInfo> columns = List.of(
                ColumnInfo.builder().name("CLA_TRAB").label("CLA_TRAB").build(),
                ColumnInfo.builder().name("NOM_TRAB").label("NOM_TRAB").build(),
                ColumnInfo.builder().name("AP_PATERNO").label("AP_PATERNO").build(),
                ColumnInfo.builder().name("AP_MATERNO").label("AP_MATERNO").build(),
                ColumnInfo.builder().name("STATUS_TRAB").label("STATUS_TRAB").build(),
                ColumnInfo.builder().name("RFC").label("RFC").build(),
                ColumnInfo.builder().name("NUM_IMSS").label("NUM_IMSS").build(),
                ColumnInfo.builder().name("FECHA_ING").label("FECHA_ING").build(),
                ColumnInfo.builder().name("FECHA_BAJA").label("FECHA_BAJA").build(),
                ColumnInfo.builder().name("FECHA_REG").label("FECHA_REG").build(),
                ColumnInfo.builder().name("CTA_CORREO").label("CTA_CORREO").build(),
                ColumnInfo.builder().name("LUGAR_NAC").label("LUGAR_NAC").build(),
                ColumnInfo.builder().name("FECHA_NAC").label("FECHA_NAC").build(),
                ColumnInfo.builder().name("NACIONALIDAD").label("NACIONALIDAD").build(),
                ColumnInfo.builder().name("SEXO").label("SEXO").build(),
                ColumnInfo.builder().name("CALLE").label("CALLE").build(),
                ColumnInfo.builder().name("COLONIA").label("COLONIA").build(),
                ColumnInfo.builder().name("CP").label("CP").build(),
                ColumnInfo.builder().name("CIUDAD").label("CIUDAD").build(),
                ColumnInfo.builder().name("ESTADO").label("ESTADO").build(),
                ColumnInfo.builder().name("TELEFONO").label("TELEFONO").build(),
                ColumnInfo.builder().name("CURP").label("CURP").build(),
                ColumnInfo.builder().name("CLA_BANCO").label("CLA_BANCO").build(),
                ColumnInfo.builder().name("CTA_BANCO").label("CTA_BANCO").build(),
                ColumnInfo.builder().name("BANCO_SUCURSAL").label("BANCO_SUCURSAL").build(),
                ColumnInfo.builder().name("BANCO_PLAZA").label("BANCO_PLAZA").build(),
                ColumnInfo.builder().name("FECHA_INI_DESCINF").label("FECHA_INI_DESCINF").build(),
                ColumnInfo.builder().name("FECHA_ING_GRUPO").label("FECHA_ING_GRUPO").build(),
                ColumnInfo.builder().name("FECHA_ULT_CAMBIO").label("FECHA_ULT_CAMBIO").build()
        );

        List<Object> row = Arrays.asList(
                1045,
                "RODRIGO   ",
                "GALLARDO  ",
                "PEREZ     ",
                "A",
                "GAPR900101XXX",
                "12345678901",
                "2020-05-15T06:00:00Z",
                null,
                "2020-05-10 08:30:00",
                "  RGALLARDO@RASSINI.COM   ",
                "PIEDRAS NEGRAS",
                "1990-01-01",
                "MEXICANA",
                "M",
                "AV INDUSTRIAL 100",
                "CENTRO",
                "26000",
                "PIEDRAS NEGRAS",
                "COAHUILA",
                "8781234567",
                "GAPR900101HCLRR01",
                12,
                "0123456789",
                "SUC 01",
                "001",
                "2021-01-15T12:00:00-06:00",
                "2020-05-15T06:00:00",
                "2026-12-01 10:15:30.500"
        );

        QueryResult result = QueryResult.builder()
                .success(true)
                .columns(columns)
                .rows(List.of(row))
                .build();

        List<EmployeeGatewayRecord> parsed = mapper.parseRows(result);
        assertEquals(1, parsed.size());

        EmployeeGatewayRecord rec = parsed.get(0);
        assertEquals(1, rec.rowNumber());
        assertEquals(1045, rec.claTrab());
        assertEquals("RODRIGO", rec.nomTrab());
        assertEquals("GALLARDO", rec.apPaterno());
        assertEquals("PEREZ", rec.apMaterno());
        assertEquals("A", rec.statusTrab());
        assertEquals("RGALLARDO@RASSINI.COM", rec.ctaCorreo());
        assertEquals(26000, rec.cp());
        assertEquals(12, rec.claBanco());
        assertEquals(LocalDateTime.of(2020, 5, 15, 6, 0, 0), rec.fechaIng());
        assertNull(rec.fechaBaja());
        assertEquals(LocalDateTime.of(2020, 5, 10, 8, 30, 0), rec.fechaReg());
        assertEquals(LocalDateTime.of(1990, 1, 1, 0, 0, 0), rec.fechaNac());
        assertEquals(LocalDateTime.of(2021, 1, 15, 12, 0, 0), rec.fechaIniDescinf());
        assertEquals(LocalDateTime.of(2020, 5, 15, 6, 0, 0), rec.fechaIngGrupo());
        assertEquals(LocalDateTime.of(2026, 12, 1, 10, 15, 30, 500_000_000), rec.fechaUltCambio());

        UserEntity entity = new UserEntity();
        mapper.applyEmployeeFields(entity, rec);
        assertEquals(1045, entity.getClaTrab());
        assertEquals("RODRIGO", entity.getNomTrab());
        assertEquals("RGALLARDO@RASSINI.COM", entity.getCtaCorreo());
        assertEquals(26000, entity.getCp());
    }

    @Test
    void parseRows_supportsCorreoAliasAndVariousTemporalTypes() {
        List<ColumnInfo> columns = List.of(
                ColumnInfo.builder().name("cla_trab").build(),
                ColumnInfo.builder().label("CORREO").build(),
                ColumnInfo.builder().name("FECHA_ING").build(),
                ColumnInfo.builder().name("FECHA_BAJA").build(),
                ColumnInfo.builder().name("FECHA_REG").build(),
                ColumnInfo.builder().name("FECHA_NAC").build(),
                ColumnInfo.builder().name("FECHA_INI_DESCINF").build(),
                ColumnInfo.builder().name("FECHA_ING_GRUPO").build(),
                ColumnInfo.builder().name("FECHA_ULT_CAMBIO").build(),
                ColumnInfo.builder().name("CP").build()
        );

        LocalDateTime ldt = LocalDateTime.of(2024, 1, 2, 3, 4);
        Instant instant = Instant.parse("2025-02-03T04:05:06Z");

        List<Object> row = Arrays.asList(
                2001L,
                "ana.lopez@rassini.com",
                ldt,
                LocalDate.of(2025, 3, 4),
                instant,
                OffsetDateTime.of(2022, 6, 7, 8, 9, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2023, 7, 8, 9, 10, 0, 0, ZoneOffset.UTC),
                instant.toEpochMilli(),
                "invalid-date",
                "not-a-number"
        );

        QueryResult result = QueryResult.builder()
                .success(true)
                .columns(columns)
                .rows(List.of(row))
                .build();

        EmployeeGatewayRecord rec = mapper.parseRows(result).get(0);
        assertEquals(2001, rec.claTrab());
        assertEquals("ana.lopez@rassini.com", rec.ctaCorreo());
        assertEquals(ldt, rec.fechaIng());
        assertEquals(LocalDateTime.of(2025, 3, 4, 0, 0), rec.fechaBaja());
        assertEquals(LocalDateTime.of(2025, 2, 3, 4, 5, 6), rec.fechaReg());
        assertEquals(LocalDateTime.of(2022, 6, 7, 8, 9), rec.fechaNac());
        assertEquals(LocalDateTime.of(2023, 7, 8, 9, 10), rec.fechaIniDescinf());
        assertEquals(LocalDateTime.of(2025, 2, 3, 4, 5, 6), rec.fechaIngGrupo());
        assertNull(rec.fechaUltCambio());
        assertNull(rec.cp());
    }

    @Test
    void parseRows_emptyOrNullResultReturnsEmptyList() {
        assertTrue(mapper.parseRows(null).isEmpty());
        assertTrue(mapper.parseRows(QueryResult.builder().success(true).rows(List.of()).build()).isEmpty());
        assertTrue(mapper.buildColumnIndexMap(null).isEmpty());
    }

    @Test
    void extractUsernameFromEmail_validAndInvalidCases() {
        assertEquals(Optional.of("rgallardo"), mapper.extractUsernameFromEmail("  RGallardo@Rassini.com "));
        assertEquals(Optional.of("juan.perez"), mapper.extractUsernameFromEmail("juan.perez@rassini.com"));
        assertTrue(mapper.extractUsernameFromEmail(null).isEmpty());
        assertTrue(mapper.extractUsernameFromEmail("   ").isEmpty());
        assertTrue(mapper.extractUsernameFromEmail("sin-arroba").isEmpty());
        assertTrue(mapper.extractUsernameFromEmail("@rassini.com").isEmpty());
        assertTrue(mapper.extractUsernameFromEmail("user@").isEmpty());
        assertTrue(mapper.extractUsernameFromEmail("a@b@c.com").isEmpty());
    }
}
