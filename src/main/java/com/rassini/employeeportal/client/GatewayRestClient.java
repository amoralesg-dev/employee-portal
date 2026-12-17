package com.rassini.employeeportal.client;

import com.rassini.employeeportal.config.GatewayProperties;
import com.rassini.employeeportal.exception.GatewayException;
import com.rassini.employeeportal.client.model.GatewayQueryRequest;
import com.rassini.employeeportal.client.model.QueryResult;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GatewayRestClient {

    private static final Logger log = LoggerFactory.getLogger(GatewayRestClient.class);

    private final RestClient restClient;
    private final GatewayProperties properties;

    public GatewayRestClient(RestClient restClient, GatewayProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public QueryResult executeQuery(GatewayQueryRequest request) {
        return execute(request, QueryResult.class);
    }

    private <T> T execute(GatewayQueryRequest request, Class<T> responseType) {
        long startNanos = System.nanoTime();
        AtomicInteger responseStatus = new AtomicInteger(HttpStatus.OK.value());

        log.info("Executing gateway query: queryCode={}, page={}, pageSize={}",
                request.queryCode(), request.page(), request.pageSize());

        try {
            T response = restClient.post()
                    .uri(properties.queryPath())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .onStatus(status -> {
                        responseStatus.set(status.value());
                        return false;
                    }, (req, res) -> {})
                    .body(responseType);

            long durationMs = elapsedMillis(startNanos);

            if (response == null) {
                log.error("Gateway returned an empty response: queryCode={}, status={}, durationMs={}",
                        request.queryCode(), responseStatus.get(), durationMs);
                throw new GatewayException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid Upstream Response",
                        "Upstream gateway returned an empty response.",
                        responseStatus.get(),
                        null
                );
            }

            log.info("Gateway query completed: queryCode={}, status={}, durationMs={}",
                    request.queryCode(), responseStatus.get(), durationMs);

            return response;
        } catch (GatewayException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            long durationMs = elapsedMillis(startNanos);
            int upstreamStatus = ex.getStatusCode().value();
            log.warn("Gateway query failed with HTTP error: queryCode={}, status={}, durationMs={}",
                    request.queryCode(), upstreamStatus, durationMs);
            throw mapHttpError(upstreamStatus, ex);
        } catch (ResourceAccessException ex) {
            long durationMs = elapsedMillis(startNanos);
            if (isTimeout(ex)) {
                log.error("Gateway query timed out: queryCode={}, durationMs={}, reason={}",
                        request.queryCode(), durationMs, ex.getClass().getSimpleName());
                throw new GatewayException(
                        HttpStatus.GATEWAY_TIMEOUT,
                        "Upstream Timeout",
                        "Request to upstream gateway timed out.",
                        ex
                );
            }
            log.error("Gateway communication error: queryCode={}, durationMs={}, reason={}",
                    request.queryCode(), durationMs, ex.getClass().getSimpleName());
            throw new GatewayException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Upstream Unavailable",
                    "Unable to communicate with upstream gateway.",
                    ex
            );
        } catch (RestClientException ex) {
            long durationMs = elapsedMillis(startNanos);
            log.error("Failed to process gateway response: queryCode={}, status={}, durationMs={}, reason={}",
                    request.queryCode(), responseStatus.get(), durationMs, ex.getClass().getSimpleName());
            throw new GatewayException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid Upstream Response",
                    "Upstream gateway returned a malformed or unreadable JSON response.",
                    responseStatus.get(),
                    ex
            );
        }
    }

    private GatewayException mapHttpError(int upstreamStatus, RestClientResponseException ex) {
        return switch (upstreamStatus) {
            case 401, 403 -> new GatewayException(
                    HttpStatus.BAD_GATEWAY,
                    "Upstream Authentication Error",
                    "Authentication with upstream gateway failed.",
                    upstreamStatus,
                    ex
            );
            case 429 -> new GatewayException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Upstream Rate Limited",
                    "Upstream gateway rate limit exceeded. Please retry later.",
                    upstreamStatus,
                    ex
            );
            case 503 -> new GatewayException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Upstream Unavailable",
                    "Upstream gateway is temporarily unavailable.",
                    upstreamStatus,
                    ex
            );
            case 504 -> new GatewayException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Upstream Timeout",
                    "Upstream gateway timed out.",
                    upstreamStatus,
                    ex
            );
            default -> new GatewayException(
                    HttpStatus.BAD_GATEWAY,
                    "Upstream Gateway Failure",
                    "Upstream gateway returned an error response.",
                    upstreamStatus,
                    ex
            );
        };
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private long elapsedMillis(long startNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
    }
}
