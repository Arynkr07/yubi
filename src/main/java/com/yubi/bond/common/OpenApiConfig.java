package com.yubi.bond.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI bondPricingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("High-Precision Bond Pricing Engine API")
                        .version("1.0.0")
                        .description("Deterministic fixed-income bond pricing, cash-flow scheduling, YTM, and risk analytics API."));
    }
}
