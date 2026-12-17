package com.rassini.employeeportal.service.impl;

import com.rassini.employeeportal.client.model.ColumnInfo;
import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.client.model.QueryResult;
import com.rassini.employeeportal.client.service.GatewayService;
import com.rassini.employeeportal.dto.EmployeeGatewayRecord;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;
import com.rassini.employeeportal.exception.BusinessException;
import com.rassini.employeeportal.exception.GatewayException;
import com.rassini.employeeportal.mapper.GatewayEmployeeMapper;
import com.rassini.employeeportal.service.UserEntitySyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserSyncServiceImplTest {

    @Mock
    private GatewayService gatewayService;

    @Mock
    private GatewayEmployeeMapper gatewayEmployeeMapper;

    @Mock
    private UserEntitySyncService userEntitySyncService;

    @InjectMocks
    private UserSyncServiceImpl service;

    private GatewayQueryRequest request;
    private List<ColumnInfo> columns;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        request = new GatewayQueryRequest("FORTIA_EMPLOYEES", null, 1, 100);
        columns = List.of(ColumnInfo.builder().name("CLA_TRAB").build());
    }

    @Test
    void loadUsersFromGateway_paginatesUntilEmptyPageIncludingPartialPage() {
        QueryResult page1 = QueryResult.builder()
                .success(true).columns(columns)
                .rows(List.of(List.of(1001), List.of(1002)))
                .page(1).pageSize(100).build();
        QueryResult page2 = QueryResult.builder()
                .success(true).columns(columns)
                .rows(List.of(List.of(1003))) // partially filled page (< pageSize) must NOT stop pagination
                .page(2).pageSize(100).build();
        QueryResult page3Empty = QueryResult.builder()
                .success(true).columns(columns)
                .rows(List.of())
                .page(3).pageSize(100).build();

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class)))
                .thenReturn(page1, page2, page3Empty);

        List<EmployeeGatewayRecord> rec1 = List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1001).ctaCorreo("a@rassini.com").build(),
                EmployeeGatewayRecord.builder().rowNumber(2).claTrab(1002).ctaCorreo("b@rassini.com").build()
        );
        List<EmployeeGatewayRecord> rec2 = List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1003).ctaCorreo("c@rassini.com").build()
        );

        when(gatewayEmployeeMapper.parseRows(page1)).thenReturn(rec1);
        when(gatewayEmployeeMapper.parseRows(page2)).thenReturn(rec2);
        when(userEntitySyncService.syncEmployees(rec1))
                .thenReturn(new UserEntitySyncService.SyncBatchResult(2, 1, 1, 0, List.of()));
        when(userEntitySyncService.syncEmployees(rec2))
                .thenReturn(new UserEntitySyncService.SyncBatchResult(1, 0, 0, 1, List.of("Row 1: skipped")));

        UserLoadSummaryResponse summary = service.loadUsersFromGateway(request);

        assertEquals("FORTIA_EMPLOYEES", summary.getQueryCode());
        assertEquals(1, summary.getPage());
        assertEquals(100, summary.getPageSize());
        assertEquals(2, summary.getPagesRetrieved());
        assertEquals(2, summary.getTotalPages());
        assertEquals(3, summary.getProcessedRows());
        assertEquals(1, summary.getCreatedCount());
        assertEquals(1, summary.getUpdatedCount());
        assertEquals(1, summary.getSkippedCount());
        assertEquals(List.of("Row 1: skipped"), summary.getSkippedDetails());

        ArgumentCaptor<GatewayQueryRequest> reqCaptor = ArgumentCaptor.forClass(GatewayQueryRequest.class);
        verify(gatewayService, times(3)).executeQuery(reqCaptor.capture());
        assertEquals(List.of(1, 2, 3), reqCaptor.getAllValues().stream().map(GatewayQueryRequest::page).toList());
        assertTrue(reqCaptor.getAllValues().stream().allMatch(r -> r.pageSize() == 100));
    }

    @Test
    void loadUsersFromGateway_emptyFirstPageStopsImmediately() {
        QueryResult emptyResult = QueryResult.builder()
                .success(true)
                .columns(columns)
                .rows(List.of())
                .totalRows(0)
                .build();

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(emptyResult);

        UserLoadSummaryResponse summary = service.loadUsersFromGateway(request);

        assertEquals(0, summary.getPagesRetrieved());
        assertEquals(0, summary.getProcessedRows());
        assertEquals(0, summary.getTotalGatewayRows());
        assertEquals(1, summary.getPage());
        assertEquals(100, summary.getPageSize());
        verify(gatewayService, times(1)).executeQuery(any());
        verifyNoInteractions(gatewayEmployeeMapper, userEntitySyncService);
    }

    @Test
    void loadUsersFromGateway_repeatedPageThrowsToPreventInfiniteLoop() {
        List<List<Object>> sameRows = List.of(List.of(1001));
        QueryResult page1 = QueryResult.builder().success(true).columns(columns).rows(sameRows).build();
        QueryResult page2Same = QueryResult.builder().success(true).columns(columns).rows(sameRows).build();

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(page1, page2Same);
        when(gatewayEmployeeMapper.parseRows(page1)).thenReturn(List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1001).ctaCorreo("a@rassini.com").build()
        ));
        when(userEntitySyncService.syncEmployees(any()))
                .thenReturn(new UserEntitySyncService.SyncBatchResult(1, 1, 0, 0, List.of()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
        assertTrue(ex.getMessage().contains("repetidamente"));
        verify(gatewayService, times(2)).executeQuery(any());
    }

    @Test
    void loadUsersFromGateway_gatewayHttpErrorPropagatesAndDoesNotStopAsSuccess() {
        QueryResult page1 = QueryResult.builder().success(true).columns(columns).rows(List.of(List.of(1001))).build();
        when(gatewayService.executeQuery(any(GatewayQueryRequest.class)))
                .thenReturn(page1)
                .thenThrow(new GatewayException(HttpStatus.GATEWAY_TIMEOUT, "Upstream Timeout", "Timeout"));
        when(gatewayEmployeeMapper.parseRows(page1)).thenReturn(List.of(
                EmployeeGatewayRecord.builder().rowNumber(1).claTrab(1001).ctaCorreo("a@rassini.com").build()
        ));
        when(userEntitySyncService.syncEmployees(any()))
                .thenReturn(new UserEntitySyncService.SyncBatchResult(1, 1, 0, 0, List.of()));

        assertThrows(GatewayException.class, () -> service.loadUsersFromGateway(request));
    }

    @Test
    void loadUsersFromGateway_nullResultThrowsBusinessException() {
        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
    }

    @Test
    void loadUsersFromGateway_unsuccessfulResultThrowsBusinessException() {
        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(QueryResult.error("ERR_SQL", "Query error"));
        BusinessException ex1 = assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
        assertTrue(ex1.getMessage().contains("Query error"));

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(QueryResult.error("ERR_CODE", null));
        BusinessException ex2 = assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
        assertTrue(ex2.getMessage().contains("ERR_CODE"));

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(QueryResult.error(null, null));
        BusinessException ex3 = assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
        assertTrue(ex3.getMessage().contains("error desconocido"));
    }

    @Test
    void loadUsersFromGateway_rowsWithoutColumnsThrowsBusinessException() {
        QueryResult malformed = QueryResult.builder()
                .success(true)
                .columns(List.of())
                .rows(List.of(List.of(1001)))
                .build();

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenReturn(malformed);

        assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
        verify(userEntitySyncService, never()).syncEmployees(any());
    }

    @Test
    void loadUsersFromGateway_preventsOverlappingConcurrentExecutions() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        when(gatewayService.executeQuery(any(GatewayQueryRequest.class))).thenAnswer(inv -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return QueryResult.builder().success(true).columns(columns).rows(List.of()).build();
        });

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<UserLoadSummaryResponse> firstRun = executor.submit(() -> service.loadUsersFromGateway(request));
            assertTrue(entered.await(5, TimeUnit.SECONDS));

            BusinessException overlapEx = assertThrows(BusinessException.class, () -> service.loadUsersFromGateway(request));
            assertTrue(overlapEx.getMessage().contains("en ejecución"));

            release.countDown();
            assertNotNull(firstRun.get(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }
}
