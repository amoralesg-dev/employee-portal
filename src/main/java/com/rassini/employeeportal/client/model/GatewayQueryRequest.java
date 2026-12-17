package com.rassini.employeeportal.client.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record GatewayQueryRequest(
        @NotBlank(message = "queryCode must not be blank")
        String queryCode,

        JsonNode params,

        @Min(value = 1, message = "page must be at least 1")
        Integer page,

        @Min(value = 1, message = "pageSize must be at least 1")
        Integer pageSize
) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_PAGE_SIZE = 1000;

    public GatewayQueryRequest {
        if (params == null || params.isNull()) {
            params = JsonNodeFactory.instance.objectNode();
        } else {
            params = params.deepCopy();
        }
        if (page == null) {
            page = DEFAULT_PAGE;
        }
        if (pageSize == null) {
            pageSize = DEFAULT_PAGE_SIZE;
        }
    }

    @AssertTrue(message = "params must be a JSON object")
    @JsonIgnore
    public boolean isParamsObject() {
        return params != null && params.isObject();
    }
}
