package com.apexcare.gateway.filter;

import com.apexcare.gateway.util.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GatewayGlobalFilterTest {

    private JwtUtil jwtUtil;
    private AuthenticationGlobalFilter authFilter;
    private CorrelationLoggingGlobalFilter correlationFilter;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", TEST_SECRET);
        jwtUtil.init();

        authFilter = new AuthenticationGlobalFilter(jwtUtil);
        correlationFilter = new CorrelationLoggingGlobalFilter();
    }

    @Test
    @DisplayName("Authentication Filter: Missing token on protected endpoint returns 401 Unauthorized")
    void testMissingTokenReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/patients/1").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain filterChain = ex -> Mono.empty();

        StepVerifier.create(authFilter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Authentication Filter: Malformed token returns 401 Unauthorized")
    void testMalformedTokenReturns401() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/patients/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token-string")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain filterChain = ex -> Mono.empty();

        StepVerifier.create(authFilter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Authentication Filter: Expired token returns 401 Unauthorized")
    void testExpiredTokenReturns401() {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .subject("doctor1")
                .claim("role", "DOCTOR")
                .issuedAt(new Date(System.currentTimeMillis() - 1000000))
                .expiration(new Date(System.currentTimeMillis() - 500000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/patients/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain filterChain = ex -> Mono.empty();

        StepVerifier.create(authFilter.filter(exchange, filterChain))
                .verifyComplete();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }

    @Test
    @DisplayName("Authentication Filter: Valid token passes through with X-User-Name and X-User-Role downstream")
    void testValidTokenPassesAndInjectsHeaders() {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        String validToken = Jwts.builder()
                .subject("doctorJohn")
                .claim("role", "DOCTOR")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/patients/1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        AtomicReference<ServerWebExchange> downstreamExchange = new AtomicReference<>();
        GatewayFilterChain filterChain = ex -> {
            downstreamExchange.set(ex);
            return Mono.empty();
        };

        StepVerifier.create(authFilter.filter(exchange, filterChain))
                .verifyComplete();

        assertNotNull(downstreamExchange.get());
        assertEquals("doctorJohn", downstreamExchange.get().getRequest().getHeaders().getFirst("X-User-Name"));
        assertEquals("DOCTOR", downstreamExchange.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertEquals("Bearer " + validToken, downstreamExchange.get().getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    @DisplayName("Authentication Filter: /auth/login and /auth/register bypass the filter")
    void testAuthEndpointsBypassFilter() {
        AtomicBoolean passedLogin = new AtomicBoolean(false);
        MockServerHttpRequest loginReq = MockServerHttpRequest.post("/auth/login").build();
        MockServerWebExchange loginExchange = MockServerWebExchange.from(loginReq);

        StepVerifier.create(authFilter.filter(loginExchange, ex -> {
                    passedLogin.set(true);
                    return Mono.empty();
                }))
                .verifyComplete();
        assertTrue(passedLogin.get());

        AtomicBoolean passedRegister = new AtomicBoolean(false);
        MockServerHttpRequest regReq = MockServerHttpRequest.post("/auth/register").build();
        MockServerWebExchange regExchange = MockServerWebExchange.from(regReq);

        StepVerifier.create(authFilter.filter(regExchange, ex -> {
                    passedRegister.set(true);
                    return Mono.empty();
                }))
                .verifyComplete();
        assertTrue(passedRegister.get());
    }

    @Test
    @DisplayName("Correlation Filter: Generates X-Correlation-Id when absent, and preserves when present")
    void testCorrelationFilterIdGenerationAndPreservation() {
        // Case 1: Absent correlation ID -> generated
        MockServerHttpRequest reqWithoutCorrId = MockServerHttpRequest.get("/api/patients").build();
        MockServerWebExchange exchange1 = MockServerWebExchange.from(reqWithoutCorrId);

        AtomicReference<String> downstreamCorrId = new AtomicReference<>();
        GatewayFilterChain chain1 = ex -> {
            downstreamCorrId.set(ex.getRequest().getHeaders().getFirst("X-Correlation-Id"));
            return Mono.empty();
        };

        StepVerifier.create(correlationFilter.filter(exchange1, chain1))
                .verifyComplete();

        assertNotNull(downstreamCorrId.get());
        assertFalse(downstreamCorrId.get().isBlank());
        assertEquals(downstreamCorrId.get(), exchange1.getResponse().getHeaders().getFirst("X-Correlation-Id"));

        // Case 2: Present correlation ID -> preserved
        String customCorrId = "CORR-" + UUID.randomUUID();
        MockServerHttpRequest reqWithCorrId = MockServerHttpRequest.get("/api/patients")
                .header("X-Correlation-Id", customCorrId)
                .build();
        MockServerWebExchange exchange2 = MockServerWebExchange.from(reqWithCorrId);

        AtomicReference<String> preservedCorrId = new AtomicReference<>();
        GatewayFilterChain chain2 = ex -> {
            preservedCorrId.set(ex.getRequest().getHeaders().getFirst("X-Correlation-Id"));
            return Mono.empty();
        };

        StepVerifier.create(correlationFilter.filter(exchange2, chain2))
                .verifyComplete();

        assertEquals(customCorrId, preservedCorrId.get());
        assertEquals(customCorrId, exchange2.getResponse().getHeaders().getFirst("X-Correlation-Id"));
    }
}
