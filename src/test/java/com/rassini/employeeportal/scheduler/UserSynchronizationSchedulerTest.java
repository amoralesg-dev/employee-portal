package com.rassini.employeeportal.scheduler;

import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.config.UserSyncSchedulerProperties;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;
import com.rassini.employeeportal.exception.GatewayException;
import com.rassini.employeeportal.service.UserSyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserSynchronizationSchedulerTest {

    @Mock
    private UserSyncService userSyncService;

    private UserSyncSchedulerProperties properties;
    private UserSynchronizationScheduler scheduler;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        properties = new UserSyncSchedulerProperties();
        properties.setEnabled(true);
        properties.setQueryCode("FORTIA_EMPLOYEES");
        properties.setPageSize(100);
        scheduler = new UserSynchronizationScheduler(userSyncService, properties);
    }

    @Test
    void synchronizeUsers_invokesSharedServiceWithConfiguredPageSizeAndFirstPage() {
        when(userSyncService.loadUsersFromGateway(any(GatewayQueryRequest.class)))
                .thenReturn(UserLoadSummaryResponse.builder()
                        .queryCode("FORTIA_EMPLOYEES")
                        .pagesRetrieved(3)
                        .processedRows(245)
                        .createdCount(200)
                        .updatedCount(45)
                        .skippedCount(0)
                        .skippedDetails(List.of())
                        .build());

        scheduler.synchronizeUsers();

        ArgumentCaptor<GatewayQueryRequest> captor = ArgumentCaptor.forClass(GatewayQueryRequest.class);
        verify(userSyncService).loadUsersFromGateway(captor.capture());
        GatewayQueryRequest sent = captor.getValue();
        assertEquals("FORTIA_EMPLOYEES", sent.queryCode());
        assertEquals(1, sent.page());
        assertEquals(100, sent.pageSize());
    }

    @Test
    void synchronizeUsers_skipsExecutionWhenDisabled() {
        properties.setEnabled(false);

        scheduler.synchronizeUsers();

        verifyNoInteractions(userSyncService);
    }

    @Test
    void synchronizeUsers_handlesExceptionsGracefullySoFutureRunsContinue() {
        when(userSyncService.loadUsersFromGateway(any(GatewayQueryRequest.class)))
                .thenThrow(new GatewayException(HttpStatus.SERVICE_UNAVAILABLE, "Upstream Unavailable", "Down"))
                .thenReturn(UserLoadSummaryResponse.builder()
                        .queryCode("FORTIA_EMPLOYEES")
                        .pagesRetrieved(1)
                        .processedRows(10)
                        .build());

        assertDoesNotThrow(() -> scheduler.synchronizeUsers());
        assertDoesNotThrow(() -> scheduler.synchronizeUsers());

        verify(userSyncService, times(2)).loadUsersFromGateway(any(GatewayQueryRequest.class));
    }
}
