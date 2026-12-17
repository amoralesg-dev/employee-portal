package com.rassini.employeeportal.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Entidad JPA que mapea la tabla {@code users} del esquema {@code iam}.
 * <p>
 * IMPORTANTE: el campo {@code passwordHash} NUNCA debe exponerse en DTOs de respuesta ni en logs.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"passwordHash", "roles", "businessUnits", "mfaSecret"})
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "username", length = 100, unique = true, nullable = false)
    private String username;

    @Column(name = "email", length = 150, unique = true, nullable = false)
    private String email;

    /**
     * Hash de contraseña — NUNCA exponer en DTOs ni logs.
     */
    @Column(name = "password_hash", length = 255, nullable = false)
    private String passwordHash;

    @Column(name = "enabled", columnDefinition = "TINYINT(1)")
    private Boolean enabled;

    @Column(name = "force_password_change", columnDefinition = "TINYINT(1)")
    @Builder.Default
    private Boolean forcePasswordChange = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // ─── Relaciones ───────────────────────────────────────────────────────────

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @Builder.Default
    private Set<RoleEntity> roles = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_business_unit",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "business_unit_id")
    )
    @Builder.Default
    private Set<BusinessUnitEntity> businessUnits = new HashSet<>();

    @Column(name = "has_all_business_units", columnDefinition = "TINYINT(1)", nullable = false)
    @Builder.Default
    private Boolean hasAllBusinessUnits = false;

    @Column(name = "mfa_enabled", columnDefinition = "TINYINT(1)", nullable = false)
    @Builder.Default
    private Boolean mfaEnabled = false;

    @Column(name = "mfa_required", columnDefinition = "TINYINT(1)", nullable = false)
    @Builder.Default
    private Boolean mfaRequired = false;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @Column(name = "mfa_secret", length = 255)
    private String mfaSecret;

    @Column(name = "mfa_enabled_at")
    private LocalDateTime mfaEnabledAt;

    /** Campos nuevos de Fortia_employees by data-gateway */

    //@Id
    @Column(name = "CLA_TRAB", nullable = false)
    private Integer claTrab;

    @Column(name = "NOM_TRAB", length = 40)
    private String nomTrab;

    @Column(name = "AP_PATERNO", length = 30)
    private String apPaterno;

    @Column(name = "AP_MATERNO", length = 30)
    private String apMaterno;

    @Column(name = "STATUS_TRAB", length = 1)
    private String statusTrab;

    @Column(name = "RFC", length = 13)
    private String rfc;

    @Column(name = "NUM_IMSS", length = 20)
    private String numImss;

    @Column(name = "FECHA_ING")
    private LocalDateTime fechaIng;

    @Column(name = "FECHA_BAJA")
    private LocalDateTime fechaBaja;

    @Column(name = "FECHA_REG")
    private LocalDateTime fechaReg;

    @Column(name = "CTA_CORREO", length = 100)
    private String ctaCorreo;

    @Column(name = "LUGAR_NAC", length = 20)
    private String lugarNac;

    @Column(name = "FECHA_NAC")
    private LocalDateTime fechaNac;

    @Column(name = "NACIONALIDAD", length = 20)
    private String nacionalidad;

    @Column(name = "SEXO", length = 1)
    private String sexo;

    @Column(name = "CALLE", length = 150)
    private String calle;

    @Column(name = "COLONIA", length = 100)
    private String colonia;

    @Column(name = "CP")
    private Integer cp;

    @Column(name = "CIUDAD", length = 25)
    private String ciudad;

    @Column(name = "ESTADO", length = 20)
    private String estado;

    @Column(name = "TELEFONO", length = 100)
    private String telefono;

    @Column(name = "CURP", length = 18)
    private String curp;

    @Column(name = "CLA_BANCO")
    private Integer claBanco;

    @Column(name = "CTA_BANCO", length = 20)
    private String ctaBanco;

    @Column(name = "BANCO_SUCURSAL", length = 25)
    private String bancoSucursal;

    @Column(name = "BANCO_PLAZA", length = 5)
    private String bancoPlaza;

    @Column(name = "FECHA_INI_DESCINF")
    private LocalDateTime fechaIniDescinf;

    @Column(name = "FECHA_ING_GRUPO")
    private LocalDateTime fechaIngGrupo;

    @Column(name = "FECHA_ULT_CAMBIO")
    private LocalDateTime fechaUltCambio;

}
