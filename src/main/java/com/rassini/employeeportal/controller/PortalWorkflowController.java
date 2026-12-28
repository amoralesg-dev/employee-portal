package com.rassini.employeeportal.controller;

import com.rassini.employeeportal.dto.ApplicationDto;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.security.CustomUserDetails;
import com.rassini.employeeportal.service.ApplicationService;
import com.rassini.employeeportal.service.UserService;
import com.rassini.employeeportal.service.WorkflowProxyService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
@Tag(name = "Workflows (BFF)", description = "Proxy autenticado hacia ms-workflow preservando la identidad del usuario")
public class PortalWorkflowController {

    private final WorkflowProxyService workflowProxyService;
    private final ApplicationService applicationService;
    private final UserService userService;

    @GetMapping(value = "/tasks/my-tasks", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar tareas pendientes del usuario autenticado")
    public ResponseEntity<String> getMyTasks(
            @RequestParam(required = false) String applicationCode,
            @RequestParam(required = false) String costCenterCode,
            Authentication authentication) {
        return workflowProxyService.getMyTasks(requireUserId(authentication), applicationCode, costCenterCode);
    }

    @PostMapping(value = "/tasks/{taskId}/complete", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Completar una tarea de aprobación como el usuario autenticado")
    public ResponseEntity<String> completeTask(
            @PathVariable String taskId,
            @RequestBody String bodyJson,
            Authentication authentication) {
        return workflowProxyService.completeTask(requireUserId(authentication), taskId, bodyJson);
    }

    @GetMapping(value = "/substitutions/my-decisions", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar historial de decisiones del usuario autenticado")
    public ResponseEntity<String> getMyDecisions(Authentication authentication) {
        return workflowProxyService.getMyDecisions(requireUserId(authentication));
    }

    @GetMapping(value = "/substitutions/my", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar delegaciones programadas del usuario autenticado")
    public ResponseEntity<String> getMySubstitutions(Authentication authentication) {
        return workflowProxyService.getMySubstitutions(requireUserId(authentication));
    }

    @PostMapping(value = "/substitutions", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Crear delegación programada para el usuario autenticado")
    public ResponseEntity<String> createSubstitution(
            @RequestBody String bodyJson,
            Authentication authentication) {
        return workflowProxyService.createSubstitution(requireUserId(authentication), bodyJson);
    }

    @PatchMapping(value = "/substitutions/{id}/cancel", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Cancelar delegación programada del usuario autenticado")
    public ResponseEntity<String> cancelSubstitution(
            @PathVariable Long id,
            @RequestBody String bodyJson,
            Authentication authentication) {
        return workflowProxyService.cancelSubstitution(requireUserId(authentication), id, bodyJson);
    }

    @GetMapping(value = "/substitutions/received-tasks", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar tareas recibidas por delegación para el usuario autenticado")
    public ResponseEntity<String> getReceivedTasks(Authentication authentication) {
        return workflowProxyService.getReceivedTasks(requireUserId(authentication));
    }

    @GetMapping(value = "/catalogs/applications", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Listar aplicaciones activas de IAM para selector de delegaciones")
    public ResponseEntity<List<ApplicationDto>> getActiveApplications() {
        return ResponseEntity.ok(applicationService.getActive());
    }

    @GetMapping(value = "/catalogs/users", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Buscar usuarios activos de IAM elegibles como sustitutos (excluye al usuario autenticado)")
    public ResponseEntity<List<Map<String, Object>>> searchActiveUsers(
            @RequestParam(required = false) String search,
            Authentication authentication) {
        String currentUsername = authentication != null ? authentication.getName() : "";
        String q = search != null ? search.trim().toLowerCase() : "";
        List<Map<String, Object>> users = userService.getUsers().stream()
                .filter(u -> Boolean.TRUE.equals(u.getEnabled()))
                .filter(u -> u.getUsername() != null && !u.getUsername().equalsIgnoreCase(currentUsername))
                .filter(u -> q.isEmpty()
                        || u.getUsername().toLowerCase().contains(q)
                        || (u.getEmail() != null && u.getEmail().toLowerCase().contains(q)))
                .limit(50)
                .map(u -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("username", u.getUsername());
                    item.put("fullName", u.getUsername());
                    item.put("email", u.getEmail() != null ? u.getEmail() : "");
                    return item;
                })
                .toList();
        return ResponseEntity.ok(users);
    }

    private Long requireUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails cud) {
            return cud.getUserEntity().getId();
        }
        throw new BusinessException("No se pudo identificar al usuario autenticado");
    }
}
