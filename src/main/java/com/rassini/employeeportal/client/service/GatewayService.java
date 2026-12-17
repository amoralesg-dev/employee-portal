package com.rassini.employeeportal.client.service;

import com.rassini.employeeportal.client.GatewayRestClient;
import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.client.model.QueryResult;
import org.springframework.stereotype.Service;

@Service
public class GatewayService {

    private final GatewayRestClient gatewayRestClient;

    public GatewayService(GatewayRestClient gatewayRestClient) {
        this.gatewayRestClient = gatewayRestClient;
    }

    public QueryResult executeQuery(GatewayQueryRequest request) {
        return gatewayRestClient.executeQuery(request);
    }
}
