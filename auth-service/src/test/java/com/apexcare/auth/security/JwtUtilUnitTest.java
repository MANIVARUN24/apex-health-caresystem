package com.apexcare.auth.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilUnitTest {

    private JwtUtil jwtUtil;
    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D6351";
    private static final String WRONG_SECRET = "999E635266556A586E3272357538782F413F4428472B4B6250645367566B5970337336763979244226452948404D9999";

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", TEST_SECRET);
        ReflectionTestUtils.setField(jwtUtil, "expirationMs", 3600000L);
        jwtUtil.init();
    }

    @Test
    @DisplayName("Generate and validate valid JWT token")
    void testValidToken() {
        String token = jwtUtil.generateToken("adminUser", "ADMIN");
        assertNotNull(token);
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("adminUser", jwtUtil.extractUsername(token));
        assertEquals("ADMIN", jwtUtil.extractRole(token));
    }

    @Test
    @DisplayName("Expired token is rejected without Thread.sleep")
    void testExpiredToken() {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Date pastIssued = new Date(System.currentTimeMillis() - 1000000);
        Date pastExpiry = new Date(System.currentTimeMillis() - 500000);

        String expiredToken = Jwts.builder()
                .subject("expiredUser")
                .claim("role", "DOCTOR")
                .issuedAt(pastIssued)
                .expiration(pastExpiry)
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtUtil.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Tampered token payload or signature is rejected")
    void testTamperedToken() {
        String token = jwtUtil.generateToken("doctor1", "DOCTOR");
        // Tamper with the token signature by modifying the last characters
        String tamperedToken = token.substring(0, token.length() - 5) + "abcde";

        assertFalse(jwtUtil.validateToken(tamperedToken));
    }

    @Test
    @DisplayName("Token signed with wrong secret is rejected")
    void testWrongSecret() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(WRONG_SECRET.getBytes(StandardCharsets.UTF_8));
        String tokenWithWrongSecret = Jwts.builder()
                .subject("hacker")
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(wrongKey, Jwts.SIG.HS256)
                .compact();

        assertFalse(jwtUtil.validateToken(tokenWithWrongSecret));
    }
}
