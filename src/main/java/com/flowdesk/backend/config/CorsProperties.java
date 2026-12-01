package com.flowdesk.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "flowdesk.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
