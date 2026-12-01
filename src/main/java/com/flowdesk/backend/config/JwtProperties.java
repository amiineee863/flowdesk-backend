package com.flowdesk.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "flowdesk.jwt")
public record JwtProperties(String secret, String issuer, Duration expiration) {
}
