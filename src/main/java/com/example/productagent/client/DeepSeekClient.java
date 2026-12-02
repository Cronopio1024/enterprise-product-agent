package com.example.productagent.client;

import com.example.productagent.client.dto.DeepSeekChatRequest;
import com.example.productagent.client.dto.DeepSeekChatResponse;
import com.example.productagent.config.DeepSeekProperties;
import com.example.productagent.exception.AgentException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Locale;

@Component
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);
    private static final int MAX_ATTEMPTS = 2;

    private final RestClient restClient;
    private final DeepSeekProperties properties;

    public DeepSeekClient(
            @Qualifier("deepSeekRestClient") RestClient restClient,
            DeepSeekProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public DeepSeekChatResponse complete(DeepSeekChatRequest request) {
        RestClientResponseException lastStatusFailure = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                DeepSeekChatResponse response = restClient.post()
                        .uri("/chat/completions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                        .accept(MediaType.APPLICATION_JSON)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request)
                        .retrieve()
                        .body(DeepSeekChatResponse.class);

                if (response == null
                        || response.choices() == null
                        || response.choices().isEmpty()
                        || response.choices().getFirst() == null
                        || response.choices().getFirst().message() == null) {
                    throw AgentException.badGateway(
                            "INVALID_UPSTREAM_RESPONSE",
                            "模型服务返回了无法识别的响应，请稍后重试。");
                }
                return response;
            } catch (RestClientResponseException exception) {
                lastStatusFailure = exception;
                if (!shouldRetry(exception) || attempt == MAX_ATTEMPTS) {
                    throw mapStatusFailure(exception);
                }
                sleepBeforeRetry(exception);
            } catch (ResourceAccessException exception) {
                log.warn("调用 DeepSeek 网络层失败: {}", rootMessage(exception));
                log.debug("DeepSeek 网络异常详情", exception);
                if (isTimeout(exception)) {
                    throw new AgentException(
                            org.springframework.http.HttpStatus.GATEWAY_TIMEOUT,
                            "UPSTREAM_TIMEOUT",
                            "模型服务响应超时，请稍后重试。",
                            exception);
                }
                throw AgentException.serviceUnavailable(
                        "UPSTREAM_UNAVAILABLE",
                        "暂时无法连接模型服务，请稍后重试。");
            }
        }

        throw mapStatusFailure(lastStatusFailure);
    }

    private boolean shouldRetry(RestClientResponseException exception) {
        int status = exception.getStatusCode().value();
        return status == 429 || status >= 500;
    }

    private AgentException mapStatusFailure(RestClientResponseException exception) {
        if (exception == null) {
            return AgentException.badGateway(
                    "INVALID_UPSTREAM_RESPONSE",
                    "模型服务未返回有效响应，请稍后重试。");
        }

        int status = exception.getStatusCode().value();
        if (status == 401 || status == 402) {
            return new AgentException(
                    org.springframework.http.HttpStatus.BAD_GATEWAY,
                    "UPSTREAM_AUTH_OR_BALANCE",
                    "模型服务凭证或账户余额异常，请联系管理员。",
                    exception);
        }
        if (status == 429) {
            return AgentException.serviceUnavailable(
                    "RATE_LIMITED",
                    "模型服务当前请求较多，请稍后重试。");
        }
        if (status == 408 || status == 504) {
            return new AgentException(
                    org.springframework.http.HttpStatus.GATEWAY_TIMEOUT,
                    "UPSTREAM_TIMEOUT",
                    "模型服务响应超时，请稍后重试。",
                    exception);
        }
        if (status >= 500) {
            return AgentException.badGateway(
                    "UPSTREAM_UNAVAILABLE",
                    "模型服务暂时不可用，请稍后重试。");
        }
        return new AgentException(
                org.springframework.http.HttpStatus.BAD_GATEWAY,
                "UPSTREAM_REQUEST_ERROR",
                "模型请求参数异常，请联系管理员。",
                exception);
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof HttpTimeoutException
                    || current instanceof SocketTimeoutException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage() == null
                ? current.getClass().getSimpleName()
                : current.getMessage();
    }

    private void sleepBeforeRetry(RestClientResponseException exception) {
        long delayMillis = 500;
        String retryAfter = exception.getResponseHeaders() == null
                ? null
                : exception.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER);
        if (retryAfter != null) {
            try {
                long seconds = Long.parseLong(retryAfter.trim());
                delayMillis = Math.min(seconds * 1000, 2000);
            } catch (NumberFormatException ignored) {
                // HTTP-date Retry-After values fall back to the short fixed delay.
            }
        }

        try {
            Thread.sleep(Duration.ofMillis(delayMillis));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw AgentException.serviceUnavailable(
                    "UPSTREAM_INTERRUPTED",
                    "模型请求被中断，请重试。");
        }
    }
}
