package com.example.coding_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

@ConfigurationProperties(prefix = "codepilot")
public record CodePilotProperties(Map<String, Price> pricing, Retry retry, String projectRoot) {
    public record Price(BigDecimal input, BigDecimal output) {}
    public record Retry(int maxAttempts, Duration initialBackoff, double multiplier, Duration maxBackoff) {}
}