package com.apexcare.patient.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServerPortHeaderFilter extends OncePerRequestFilter {

    @Value("${HOSTNAME:}")
    private String hostname;

    @Value("${server.port:8082}")
    private String serverPort;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String servedBy = (hostname != null && !hostname.isBlank()) ? hostname : serverPort;
        response.setHeader("X-Served-By", servedBy);
        filterChain.doFilter(request, response);
    }
}
