package com.rassini.employeeportal.service;

import org.springframework.http.ResponseEntity;

public interface WorkflowProxyService {

    ResponseEntity<String> getMyTasks(Long userId, String applicationCode, String costCenterCode);

    ResponseEntity<String> completeTask(Long userId, String taskId, String bodyJson);

    ResponseEntity<String> getMyDecisions(Long userId);

    ResponseEntity<String> getMySubstitutions(Long userId);

    ResponseEntity<String> createSubstitution(Long userId, String bodyJson);

    ResponseEntity<String> cancelSubstitution(Long userId, Long id, String bodyJson);

    ResponseEntity<String> getReceivedTasks(Long userId);
}
