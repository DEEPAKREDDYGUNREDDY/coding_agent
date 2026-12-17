package com.example.coding_agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.Map;

@ConfigurationProperties(prefix = "codepilot")
public record CodePilotProperties(Map<String, Price> pricing) {
    public record Price(BigDecimal input, BigDecimal output) {}
}