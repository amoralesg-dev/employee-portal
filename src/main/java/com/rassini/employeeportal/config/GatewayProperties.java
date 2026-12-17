package com.rassini.employeeportal.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "gateway.client")
public record GatewayProperties(
        @NotBlank(message = "gateway.client.base-url must not be blank")
        String baseUrl,

        @NotBlank(message = "gateway.client.query-path must not be blank")
        String queryPath,

        @NotBlank(message = "gateway.client.api-key must not be blank")
        String apiKey,

        @NotNull(message = "gateway.client.connect-timeout must not be null")
        Duration connectTimeout,

        @NotNull(message = "gateway.client.read-timeout must not be null")
        Duration readTimeout
) {

    @AssertTrue(message = "gateway.client.connect-timeout must be positive")
    public boolean isConnectTimeoutPositive() {
        return connectTimeout == null || (!connectTimeout.isZero() && !connectTimeout.isNegative());
    }

    @AssertTrue(message = "gateway.client.read-timeout must be positive")
    public boolean isReadTimeoutPositive() {
        return readTimeout == null || (!readTimeout.isZero() && !readTimeout.isNegative());
    }

    @Override
    public String toString() {
        return "GatewayProperties[baseUrl=%s, queryPath=%s, apiKey=***, connectTimeout=%s, readTimeout=%s]"
                .formatted(baseUrl, queryPath, connectTimeout, readTimeout);
    }
}
