package com.rassini.employeeportal.service.impl;

import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.rassini.employeeportal.dto.response.BusinessUnitResponse;
import com.rassini.employeeportal.dto.response.UserAccessContextResponse;
import com.rassini.employeeportal.entity.UserEntity;
import com.rassini.employeeportal.exception.ResourceNotFoundException;
import com.rassini.employeeportal.repository.UserRepository;
import com.rassini.employeeportal.service.AccessContextService;
import com.rassini.employeeportal.service.WorkflowProxyService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkflowProxyServiceImpl implements WorkflowProxyService {

    private final UserRepository userRepository;
    private final AccessContextService accessContextService;
    private final JWKSource<SecurityContext> jwkSource;

    @Value("${corporate.workflow.base-url:http://localhost:8085/ms-workflow/api/v1/workflows}")
    private String workflowBaseUrl;

    @Value("${app.security.oauth2.authorizationserver.issuer:http://localhost:8083/employee-portal}")
    private String issuer;

    private final RestClient restClient = RestClient.builder()
            .requestFactory(new JdkClientHttpRequestFactory())
            .build();

    @Override
    public ResponseEntity<String> getMyTasks(Long userId, String applicationCode, String costCenterCode) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromHttpUrl(workflowBaseUrl + "/tasks/my-tasks");
        if (applicationCode != null && !applicationCode.isBlank()) {
            uri.queryParam("applicationCode", applicationCode.trim());
        }
        if (costCenterCode != null && !costCenterCode.isBlank()) {
            uri.queryParam("costCenterCode", costCenterCode.trim());
        }
        return forward(userId, HttpMethod.GET, uri.toUriString(), null);
    }

    @Override
    public ResponseEntity<String> completeTask(Long userId, String taskId, String bodyJson) {
        String url = UriComponentsBuilder.fromHttpUrl(workflowBaseUrl)
                .pathSegment("tasks", taskId, "complete")
                .toUriString();
        return forward(userId, HttpMethod.POST, url, bodyJson);
    }

    @Override
    public ResponseEntity<String> getMyDecisions(Long userId) {
        return forward(userId, HttpMethod.GET, workflowBaseUrl + "/substitutions/my-decisions", null);
    }

    @Override
    public ResponseEntity<String> getMySubstitutions(Long userId) {
        return forward(userId, HttpMethod.GET, workflowBaseUrl + "/substitutions/my", null);
    }

    @Override
    public ResponseEntity<String> createSubstitution(Long userId, String bodyJson) {
        return forward(userId, HttpMethod.POST, workflowBaseUrl + "/substitutions", bodyJson);
    }

    @Override
    public ResponseEntity<String> cancelSubstitution(Long userId, Long id, String bodyJson) {
        String url = UriComponentsBuilder.fromHttpUrl(workflowBaseUrl)
                .pathSegment("substitutions", String.valueOf(id), "cancel")
                .toUriString();
        return forward(userId, HttpMethod.PATCH, url, bodyJson);
    }

    @Override
    public ResponseEntity<String> getReceivedTasks(Long userId) {
        return forward(userId, HttpMethod.GET, workflowBaseUrl + "/substitutions/received-tasks", null);
    }

    private ResponseEntity<String> forward(Long userId, HttpMethod method, String url, String bodyJson) {
        String bearerToken = mintUserRs256Token(userId);
        try {
            RestClient.RequestBodySpec req = restClient.method(method)
                    .uri(url)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .accept(MediaType.APPLICATION_JSON);

            if (bodyJson != null) {
                req = req.contentType(MediaType.APPLICATION_JSON).body(bodyJson);
            }

            ResponseEntity<String> upstream = req.retrieve().toEntity(String.class);
            return ResponseEntity.status(upstream.getStatusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(upstream.getBody());
        } catch (RestClientResponseException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(ex.getResponseBodyAsString());
        }
    }

    private String mintUserRs256Token(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", "id", userId));
        UserAccessContextResponse ctx = accessContextService.getAccessContext(userId);

        List<String> roles = ctx.getRoles() != null ? ctx.getRoles() : List.of();
        List<String> permissions = ctx.getPermissions() != null ? ctx.getPermissions() : List.of();
        String buCodes = ctx.getBusinessUnits() == null ? "" : ctx.getBusinessUnits().stream()
                .map(BusinessUnitResponse::getCode)
                .filter(c -> c != null && !c.isBlank())
                .collect(Collectors.joining(","));

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("userId", user.getId())
                .claim("email", user.getEmail())
                .claim("roles", roles)
                .claim("permissions", permissions)
                .claim("bu", buCodes)
                .build();

        NimbusJwtEncoder encoder = new NimbusJwtEncoder(jwkSource);
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
