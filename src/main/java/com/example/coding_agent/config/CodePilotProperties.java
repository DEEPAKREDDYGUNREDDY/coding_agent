package com.example.coding_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Map;
import java.time.Duration;

@ConfigurationProperties(prefix = "codepilot")
public record CodePilotProperties(Map<String, Price> pricing, Retry retry) {
    public record Price(BigDecimal input, BigDecimal output) {}
    public record Retry(int maxAttempts, Duration initialBackoff, double multiplier, Duration maxBackoff) {}
}