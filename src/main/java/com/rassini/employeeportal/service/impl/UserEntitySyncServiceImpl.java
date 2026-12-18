package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.entity.RoleEntity;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.mapper.GatewayEmployeeMapper;
import com.rassini.employeeportal.repository.UserRepository;
import com.rassini.employeeportal.service.UserEntitySyncService;
import com.rassini.employeeportal.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Implementación transaccional de {@link UserEntitySyncService}.
 * <p>
 * Consulta en bloque los usuarios existentes en {@code users} por {@code username} y {@code email},
 * actualiza los registros coincidentes preservando sus datos IAM/seguridad y crea los faltantes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserEntitySyncServiceImpl implements UserEntitySyncService {

    private static final String STATUS_INACTIVE = "B";

    private final UserRepository userRepository;
    private final UserRoleService userRoleService;
    private final GatewayEmployeeMapper gatewayEmployeeMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.user-sync.default-password}")
    private String defaultPassword;

    @Override
    @Transactional
    public SyncBatchResult syncEmployees(List<EmployeeGatewayRecord> records) {
        if (records == null || records.isEmpty()) {
            return SyncBatchResult.empty();
        }

        RoleEntity defaultRole = userRoleService.resolveDefaultPortalRole();

        Set<String> candidateUsernames = collectCandidateUsernames(records);
        Set<String> candidateEmails = collectCandidateEmails(records);

        Map<String, UserEntity> usersByUsername = loadUsersIndexedByUsername(candidateUsernames);
        Map<String, UserEntity> usersByEmail = loadUsersIndexedByEmail(candidateEmails);
        Map<String, UserEntity> pendingSaves = new LinkedHashMap<>();

        List<String> skippedDetails = new ArrayList<>();
        int createdCount = 0;
        int updatedCount = 0;
        LocalDateTime now = LocalDateTime.now();

        for (EmployeeGatewayRecord record : records) {
            Optional<String> usernameOpt = gatewayEmployeeMapper.extractUsernameFromEmail(record.ctaCorreo());
            if (usernameOpt.isEmpty()) {
                skippedDetails.add(formatSkipReason(record, "correo faltante o inválido"));
                continue;
            }
            if (record.claTrab() == null) {
                skippedDetails.add(formatSkipReason(record, "CLA_TRAB faltante"));
                continue;
            }

            String username = usernameOpt.get();
            String normalizedEmail = gatewayEmployeeMapper.normalizeEmail(record.ctaCorreo());
            UserEntity existingUser = usersByUsername.get(username);

            if (existingUser != null) {
                updateExistingUser(existingUser, normalizedEmail, record, defaultRole, usersByEmail, now);
                pendingSaves.put(username, existingUser);
                updatedCount++;
            } else if (usersByEmail.containsKey(normalizedEmail)) {
                log.warn("Fila {} (CLA_TRAB={}) omitida: el email '{}' ya pertenece a otro usuario",
                        record.rowNumber(), record.claTrab(), normalizedEmail);
                skippedDetails.add(formatSkipReason(record, "email ya asignado a otro usuario"));
            } else {
                UserEntity newUser = buildNewUser(username, normalizedEmail, record, defaultRole, now);
                usersByUsername.put(username, newUser);
                usersByEmail.put(normalizedEmail, newUser);
                pendingSaves.put(username, newUser);
                createdCount++;
            }
        }

        if (!pendingSaves.isEmpty()) {
            userRepository.saveAll(pendingSaves.values());
        }

        log.info("Sincronización de usuarios completada: processed={}, created={}, updated={}, skipped={}",
                records.size(), createdCount, updatedCount, skippedDetails.size());

        return new SyncBatchResult(
                records.size(),
                createdCount,
                updatedCount,
                skippedDetails.size(),
                List.copyOf(skippedDetails)
        );
    }

    // ─── Helpers privados ────────────────────────────────────────────────────

    private Set<String> collectCandidateUsernames(List<EmployeeGatewayRecord> records) {
        Set<String> usernames = new HashSet<>();
        for (EmployeeGatewayRecord record : records) {
            gatewayEmployeeMapper.extractUsernameFromEmail(record.ctaCorreo())
                    .ifPresent(usernames::add);
        }
        return usernames;
    }

    private Set<String> collectCandidateEmails(List<EmployeeGatewayRecord> records) {
        Set<String> emails = new HashSet<>();
        for (EmployeeGatewayRecord record : records) {
            String normalized = gatewayEmployeeMapper.normalizeEmail(record.ctaCorreo());
            if (normalized != null) {
                emails.add(normalized);
            }
        }
        return emails;
    }

    private Map<String, UserEntity> loadUsersIndexedByUsername(Set<String> usernames) {
        Map<String, UserEntity> result = new HashMap<>();
        if (usernames.isEmpty()) {
            return result;
        }
        for (UserEntity user : userRepository.findByUsernameIn(usernames)) {
            if (user.getUsername() != null) {
                result.put(user.getUsername().trim().toLowerCase(Locale.ROOT), user);
            }
        }
        return result;
    }

    private Map<String, UserEntity> loadUsersIndexedByEmail(Set<String> emails) {
        Map<String, UserEntity> result = new HashMap<>();
        if (emails.isEmpty()) {
            return result;
        }
        for (UserEntity user : userRepository.findByEmailIn(emails)) {
            String normalized = gatewayEmployeeMapper.normalizeEmail(user.getEmail());
            if (normalized != null) {
                result.put(normalized, user);
            }
        }
        return result;
    }

    private void updateExistingUser(
            UserEntity existingUser,
            String normalizedEmail,
            EmployeeGatewayRecord record,
            RoleEntity defaultRole,
            Map<String, UserEntity> usersByEmail,
            LocalDateTime now
    ) {
        updateEmailIfAvailable(existingUser, normalizedEmail, usersByEmail);
        gatewayEmployeeMapper.applyEmployeeFields(existingUser, record);
        userRoleService.ensureRoleAssigned(existingUser, defaultRole);
        existingUser.setUpdatedAt(now);
    }

    private void updateEmailIfAvailable(
            UserEntity existingUser,
            String normalizedEmail,
            Map<String, UserEntity> usersByEmail
    ) {
        UserEntity currentEmailOwner = usersByEmail.get(normalizedEmail);
        if (currentEmailOwner != null && currentEmailOwner != existingUser) {
            log.warn("Se conserva el email actual del usuario '{}' porque '{}' pertenece a otro usuario",
                    existingUser.getUsername(), normalizedEmail);
            return;
        }

        String previousEmail = gatewayEmployeeMapper.normalizeEmail(existingUser.getEmail());
        if (previousEmail != null && !previousEmail.equals(normalizedEmail)) {
            usersByEmail.remove(previousEmail);
        }
        existingUser.setEmail(normalizedEmail);
        usersByEmail.put(normalizedEmail, existingUser);
    }

    private UserEntity buildNewUser(
            String username,
            String normalizedEmail,
            EmployeeGatewayRecord record,
            RoleEntity defaultRole,
            LocalDateTime now
    ) {
        UserEntity user = UserEntity.builder()
                .username(username)
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(defaultPassword))
                .enabled(resolveInitialEnabled(record.statusTrab()))
                .forcePasswordChange(true)
                .hasAllBusinessUnits(false)
                .mfaEnabled(false)
                .mfaRequired(false)
                .createdAt(now)
                .updatedAt(now)
                .build();

        gatewayEmployeeMapper.applyEmployeeFields(user, record);
        userRoleService.ensureRoleAssigned(user, defaultRole);
        return user;
    }

    private boolean resolveInitialEnabled(String statusTrab) {
        return statusTrab == null || !STATUS_INACTIVE.equalsIgnoreCase(statusTrab.trim());
    }

    private String formatSkipReason(EmployeeGatewayRecord record, String reason) {
        return "Row " + record.rowNumber() + " (CLA_TRAB=" + record.claTrab() + "): " + reason;
    }
}
