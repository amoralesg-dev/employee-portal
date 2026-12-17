package com.rassini.employeeportal.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.dto.response.UserLoadSummaryResponse;
import com.rassini.employeeportal.security.JwtService;
import com.rassini.employeeportal.service.AccessContextService;
import com.rassini.employeeportal.service.UserService;
import com.rassini.employeeportal.service.UserSyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserControllerLoadUsersTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private AccessContextService accessContextService;

    @MockBean
    private UserSyncService userSyncService;

    @MockBean
    private JwtService jwtService;

    @MockBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser
    void loadUsers_returnsSummaryWrappedInApiResponse() throws Exception {
        GatewayQueryRequest request = new GatewayQueryRequest("FORTIA_EMPLOYEES", null, 1, 1000);
        UserLoadSummaryResponse summary = UserLoadSummaryResponse.builder()
                .queryCode("FORTIA_EMPLOYEES")
                .page(1)
                .pageSize(1000)
                .totalPages(1)
                .totalGatewayRows(2)
                .processedRows(2)
                .createdCount(1)
                .updatedCount(1)
                .skippedCount(0)
                .skippedDetails(List.of())
                .build();

        when(userSyncService.loadUsersFromGateway(any(GatewayQueryRequest.class))).thenReturn(summary);

        mockMvc.perform(post("/api/v1/users/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.queryCode").value("FORTIA_EMPLOYEES"))
                .andExpect(jsonPath("$.data.createdCount").value(1))
                .andExpect(jsonPath("$.data.updatedCount").value(1))
                .andExpect(jsonPath("$.data.skippedCount").value(0));
    }
}
