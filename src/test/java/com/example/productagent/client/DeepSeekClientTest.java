package com.example.productagent.client;

import com.example.productagent.client.dto.ChatMessage;
import com.example.productagent.client.dto.DeepSeekChatRequest;
import com.example.productagent.client.dto.ThinkingConfig;
import com.example.productagent.config.DeepSeekProperties;
import com.example.productagent.exception.AgentException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DeepSeekClientTest {

    private final DeepSeekProperties properties = new DeepSeekProperties(
            "https://api.deepseek.com",
            "test-key",
            "deepseek-flash",
            Duration.ofSeconds(5),
            Duration.ofSeconds(45),
            1200);

    @Test
    void shouldMapAuthenticationFailureWithoutRetry() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl());
        var server = org.springframework.test.web.client.MockRestServiceServer
                .bindTo(builder)
                .build();
        RestClient restClient = builder.build();
        server.expect(requestTo("https://api.deepseek.com/chat/completions"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> new DeepSeekClient(restClient, properties).complete(request()));

        assertEquals("UPSTREAM_AUTH_OR_BALANCE", exception.getCode());
        server.verify();
    }

    @Test
    void shouldRetryRateLimitOnceAndMapFinalFailure() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl());
        var server = org.springframework.test.web.client.MockRestServiceServer
                .bindTo(builder)
                .build();
        RestClient restClient = builder.build();
        server.expect(times(2), requestTo("https://api.deepseek.com/chat/completions"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> new DeepSeekClient(restClient, properties).complete(request()));

        assertEquals("RATE_LIMITED", exception.getCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatus());
        server.verify();
    }

    @Test
    void shouldRetryServerFailureOnceAndMapFinalFailure() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl());
        var server = org.springframework.test.web.client.MockRestServiceServer
                .bindTo(builder)
                .build();
        RestClient restClient = builder.build();
        server.expect(times(2), requestTo("https://api.deepseek.com/chat/completions"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> new DeepSeekClient(restClient, properties).complete(request()));

        assertEquals("UPSTREAM_UNAVAILABLE", exception.getCode());
        server.verify();
    }

    @Test
    void shouldRejectMalformedResponse() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.baseUrl());
        var server = org.springframework.test.web.client.MockRestServiceServer
                .bindTo(builder)
                .build();
        RestClient restClient = builder.build();
        server.expect(requestTo("https://api.deepseek.com/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        AgentException exception = assertThrows(
                AgentException.class,
                () -> new DeepSeekClient(restClient, properties).complete(request()));

        assertEquals("INVALID_UPSTREAM_RESPONSE", exception.getCode());
        server.verify();
    }

    @Test
    void shouldMapReadTimeoutWithoutRetry() {
        RestClient restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory((uri, method) -> {
                    throw new IOException(HttpMethod.POST.name() + " timed out");
                })
                .build();

        AgentException exception = assertThrows(
                AgentException.class,
                () -> new DeepSeekClient(restClient, properties).complete(request()));

        assertEquals("UPSTREAM_TIMEOUT", exception.getCode());
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, exception.getStatus());
    }

    private DeepSeekChatRequest request() {
        return new DeepSeekChatRequest(
                properties.model(),
                List.of(ChatMessage.user("测试问题")),
                false,
                properties.maxOutputTokens(),
                new ThinkingConfig("disabled"));
    }
}
