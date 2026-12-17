
package com.example.coding_agent.Service;

import com.example.coding_agent.Model.ModelResponse;
import com.example.coding_agent.config.CodePilotProperties;
import com.example.coding_agent.config.CodePilotProperties.Price;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Component
public class CostCalculator {

    private static final BigDecimal ONE_MILLION = BigDecimal.valueOf(1_000_000);

    private final Map<String, Price> pricing;

    public CostCalculator(CodePilotProperties properties) {
        this.pricing = properties.pricing() == null ? Map.of() : properties.pricing();
    }

    /** cost = input * inputPrice / 1M  +  output * outputPrice / 1M */
    public BigDecimal cost(String model, long inputTokens, long outputTokens) {
        Price price = pricing.get(model);
        if (price == null) {
            throw new IllegalArgumentException("No pricing configured for model: " + model);
        }
        BigDecimal inputCost  = price.input().multiply(BigDecimal.valueOf(inputTokens));
        BigDecimal outputCost = price.output().multiply(BigDecimal.valueOf(outputTokens));
        return inputCost.add(outputCost).divide(ONE_MILLION, 6, RoundingMode.HALF_UP);
    }

    public BigDecimal cost(ModelResponse response) {
        return cost(response.model(), response.inputTokens(), response.outputTokens());
    }
}