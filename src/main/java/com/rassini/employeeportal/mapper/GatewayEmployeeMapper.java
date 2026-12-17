package com.rassini.employeeportal.mapper;

import com.rassini.employeeportal.client.model.ColumnInfo;
import com.rassini.employeeportal.client.model.QueryResult;
import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.entity.UserEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Mapper responsable de transformar la respuesta tabular ({@code columns} + {@code rows})
 * del Data Gateway en registros tipados {@link EmployeeGatewayRecord} y aplicar sus campos
 * sobre {@link UserEntity}.
 */
@Slf4j
@Component
public class GatewayEmployeeMapper {

    private static final int MAX_USERNAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 150;

    private static final DateTimeFormatter SQL_DATETIME_SECONDS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter SQL_DATETIME_MILLIS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /**
     * Convierte las columnas y filas de un {@link QueryResult} en una lista tipada de empleados.
     */
    public List<EmployeeGatewayRecord> parseRows(QueryResult queryResult) {
        if (queryResult == null || queryResult.getRows() == null || queryResult.getRows().isEmpty()) {
            return Collections.emptyList();
        }

        Map<String, Integer> columnIndex = buildColumnIndexMap(queryResult.getColumns());
        List<List<Object>> rows = queryResult.getRows();
        List<EmployeeGatewayRecord> records = new ArrayList<>(rows.size());

        for (int i = 0; i < rows.size(); i++) {
            records.add(mapRowToRecord(i + 1, rows.get(i), columnIndex));
        }

        return records;
    }

    /**
     * Construye un mapa nombre-de-columna (mayúsculas) -> índice posicional usando
     * {@code name} y {@code label} de las definiciones de columnas.
     */
    public Map<String, Integer> buildColumnIndexMap(List<ColumnInfo> columns) {
        if (columns == null || columns.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<String, Integer> indexMap = new HashMap<>(columns.size() * 2);
        for (int i = 0; i < columns.size(); i++) {
            ColumnInfo column = columns.get(i);
            if (column == null) {
                continue;
            }
            registerColumnKey(indexMap, column.getName(), i);
            registerColumnKey(indexMap, column.getLabel(), i);
        }
        return indexMap;
    }

    /**
     * Extrae el {@code username} tomando la parte del correo anterior al carácter {@code @},
     * normalizado en minúsculas y sin espacios alrededor.
     */
    public Optional<String> extractUsernameFromEmail(String email) {
        String normalized = normalizeEmail(email);
        if (normalized == null || normalized.length() > MAX_EMAIL_LENGTH) {
            return Optional.empty();
        }

        int atIndex = normalized.indexOf('@');
        if (atIndex <= 0 || atIndex == normalized.length() - 1 || normalized.indexOf('@', atIndex + 1) != -1) {
            return Optional.empty();
        }

        String localPart = normalized.substring(0, atIndex).trim();
        if (localPart.isEmpty() || localPart.length() > MAX_USERNAME_LENGTH) {
            return Optional.empty();
        }
        return Optional.of(localPart);
    }

    /**
     * Normaliza un correo electrónico eliminando espacios y convirtiendo a minúsculas.
     */
    public String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim();
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Copia los 29 campos de empleado provenientes de Fortia hacia la entidad {@link UserEntity}.
     * No modifica credenciales ni relaciones IAM del usuario.
     */
    public void applyEmployeeFields(UserEntity target, EmployeeGatewayRecord source) {
        target.setClaTrab(source.claTrab());
        target.setNomTrab(source.nomTrab());
        target.setApPaterno(source.apPaterno());
        target.setApMaterno(source.apMaterno());
        target.setStatusTrab(source.statusTrab());
        target.setRfc(source.rfc());
        target.setNumImss(source.numImss());
        target.setFechaIng(source.fechaIng());
        target.setFechaBaja(source.fechaBaja());
        target.setFechaReg(source.fechaReg());
        target.setCtaCorreo(source.ctaCorreo());
        target.setLugarNac(source.lugarNac());
        target.setFechaNac(source.fechaNac());
        target.setNacionalidad(source.nacionalidad());
        target.setSexo(source.sexo());
        target.setCalle(source.calle());
        target.setColonia(source.colonia());
        target.setCp(source.cp());
        target.setCiudad(source.ciudad());
        target.setEstado(source.estado());
        target.setTelefono(source.telefono());
        target.setCurp(source.curp());
        target.setClaBanco(source.claBanco());
        target.setCtaBanco(source.ctaBanco());
        target.setBancoSucursal(source.bancoSucursal());
        target.setBancoPlaza(source.bancoPlaza());
        target.setFechaIniDescinf(source.fechaIniDescinf());
        target.setFechaIngGrupo(source.fechaIngGrupo());
        target.setFechaUltCambio(source.fechaUltCambio());
    }

    // ─── Helpers privados de mapeo y conversión ──────────────────────────────

    private EmployeeGatewayRecord mapRowToRecord(int rowNumber, List<Object> row, Map<String, Integer> columnIndex) {
        return EmployeeGatewayRecord.builder()
                .rowNumber(rowNumber)
                .claTrab(readInteger(row, columnIndex, "CLA_TRAB"))
                .nomTrab(readString(row, columnIndex, "NOM_TRAB"))
                .apPaterno(readString(row, columnIndex, "AP_PATERNO"))
                .apMaterno(readString(row, columnIndex, "AP_MATERNO"))
                .statusTrab(readString(row, columnIndex, "STATUS_TRAB"))
                .rfc(readString(row, columnIndex, "RFC"))
                .numImss(readString(row, columnIndex, "NUM_IMSS"))
                .fechaIng(readDateTime(row, columnIndex, "FECHA_ING"))
                .fechaBaja(readDateTime(row, columnIndex, "FECHA_BAJA"))
                .fechaReg(readDateTime(row, columnIndex, "FECHA_REG"))
                .ctaCorreo(readString(row, columnIndex, "CTA_CORREO", "CORREO"))
                .lugarNac(readString(row, columnIndex, "LUGAR_NAC"))
                .fechaNac(readDateTime(row, columnIndex, "FECHA_NAC"))
                .nacionalidad(readString(row, columnIndex, "NACIONALIDAD"))
                .sexo(readString(row, columnIndex, "SEXO"))
                .calle(readString(row, columnIndex, "CALLE"))
                .colonia(readString(row, columnIndex, "COLONIA"))
                .cp(readInteger(row, columnIndex, "CP"))
                .ciudad(readString(row, columnIndex, "CIUDAD"))
                .estado(readString(row, columnIndex, "ESTADO"))
                .telefono(readString(row, columnIndex, "TELEFONO"))
                .curp(readString(row, columnIndex, "CURP"))
                .claBanco(readInteger(row, columnIndex, "CLA_BANCO"))
                .ctaBanco(readString(row, columnIndex, "CTA_BANCO"))
                .bancoSucursal(readString(row, columnIndex, "BANCO_SUCURSAL"))
                .bancoPlaza(readString(row, columnIndex, "BANCO_PLAZA"))
                .fechaIniDescinf(readDateTime(row, columnIndex, "FECHA_INI_DESCINF"))
                .fechaIngGrupo(readDateTime(row, columnIndex, "FECHA_ING_GRUPO"))
                .fechaUltCambio(readDateTime(row, columnIndex, "FECHA_ULT_CAMBIO"))
                .build();
    }

    private void registerColumnKey(Map<String, Integer> indexMap, String rawKey, int index) {
        if (rawKey == null) {
            return;
        }
        String normalized = rawKey.trim().toUpperCase(Locale.ROOT);
        if (!normalized.isEmpty()) {
            indexMap.putIfAbsent(normalized, index);
        }
    }

    private Object readRawValue(List<Object> row, Map<String, Integer> columnIndex, String... columnNames) {
        if (row == null) {
            return null;
        }
        for (String name : columnNames) {
            Integer idx = columnIndex.get(name);
            if (idx != null && idx >= 0 && idx < row.size()) {
                return row.get(idx);
            }
        }
        return null;
    }

    private String readString(List<Object> row, Map<String, Integer> columnIndex, String... columnNames) {
        Object value = readRawValue(row, columnIndex, columnNames);
        if (value == null) {
            return null;
        }
        String trimmed = value.toString().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Integer readInteger(List<Object> row, Map<String, Integer> columnIndex, String... columnNames) {
        Object value = readRawValue(row, columnIndex, columnNames);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = value.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException ex) {
            log.warn("No se pudo convertir el valor '{}' a Integer para columna {}", text, columnNames[0]);
            return null;
        }
    }

    private LocalDateTime readDateTime(List<Object> row, Map<String, Integer> columnIndex, String... columnNames) {
        Object value = readRawValue(row, columnIndex, columnNames);
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof LocalDate ld) {
            return ld.atStartOfDay();
        }
        if (value instanceof Instant instant) {
            return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        }
        if (value instanceof OffsetDateTime odt) {
            return odt.toLocalDateTime();
        }
        if (value instanceof ZonedDateTime zdt) {
            return zdt.toLocalDateTime();
        }
        if (value instanceof Number epochMillis) {
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis.longValue()), ZoneOffset.UTC);
        }
        return parseDateTimeString(value.toString().trim(), columnNames[0]);
    }

    private LocalDateTime parseDateTimeString(String text, String columnName) {
        if (text.isEmpty()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // Intenta otros formatos ISO / SQL
        }
        try {
            return LocalDateTime.parse(text, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {
            // Continúa
        }
        try {
            return LocalDateTime.parse(text, SQL_DATETIME_MILLIS);
        } catch (DateTimeParseException ignored) {
            // Continúa
        }
        try {
            return LocalDateTime.parse(text, SQL_DATETIME_SECONDS);
        } catch (DateTimeParseException ignored) {
            // Continúa
        }
        try {
            return LocalDate.parse(text, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay();
        } catch (DateTimeParseException ex) {
            log.warn("No se pudo convertir el valor '{}' a LocalDateTime para columna {}", text, columnName);
            return null;
        }
    }
}
