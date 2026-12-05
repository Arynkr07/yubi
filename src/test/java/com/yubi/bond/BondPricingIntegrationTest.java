package com.yubi.bond;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BondPricingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void actuatorHealthAndOpenApiDocs_areAccessible() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
    }

    @Test
    void fullEndToEndBondLifecyclePricingYtmAnalyticsAndBulkWorkflow() throws Exception {
        // 1. Seeded Flyway bonds exist
        mockMvc.perform(get("/api/v1/bonds"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)));

        // 2. Create bond
        String createPayload = """
                {
                  "bondCode": "IT-5Y-USD",
                  "faceValue": 1000.00,
                  "couponRate": 0.06,
                  "couponFrequency": "SEMIANNUAL",
                  "issueDate": "2025-01-15",
                  "maturityDate": "2030-01-15",
                  "settlementDate": "2025-04-15",
                  "currency": "USD",
                  "dayCountConvention": "THIRTY_360_US",
                  "redemptionValue": 1000.00
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/bonds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bondCode").value("IT-5Y-USD"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String bondId = created.get("id").asText();

        // 3. Get bond and cashflows
        mockMvc.perform(get("/api/v1/bonds/" + bondId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bondId));

        mockMvc.perform(get("/api/v1/bonds/" + bondId + "/cashflows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPeriods").value(10));

        // 4. Price bond
        String pricePayload = """
                {
                  "bondId": "%s",
                  "yield": 0.055
                }
                """.formatted(bondId);

        MvcResult priceResult = mockMvc.perform(post("/api/v1/pricing/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pricePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleanPrice").isNumber())
                .andExpect(jsonPath("$.dirtyPrice").isNumber())
                .andExpect(jsonPath("$.accruedInterest").value(15.0))
                .andReturn();

        double cleanPrice = objectMapper.readTree(priceResult.getResponse().getContentAsString())
                .get("cleanPrice").asDouble();

        // 5. YTM round trip
        String ytmPayload = """
                {
                  "bondId": "%s",
                  "targetPrice": %s,
                  "priceType": "CLEAN"
                }
                """.formatted(bondId, cleanPrice);

        MvcResult ytmResult = mockMvc.perform(post("/api/v1/pricing/yield-to-maturity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ytmPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.converged").value(true))
                .andReturn();

        double solvedYtm = objectMapper.readTree(ytmResult.getResponse().getContentAsString())
                .get("yieldToMaturity").asDouble();
        assertThat(Math.abs(solvedYtm - 0.055)).isLessThan(1e-5);

        // 6. Duration, convexity, sensitivity
        String analyticsPayload = """
                {
                  "bondId": "%s",
                  "yield": 0.055
                }
                """.formatted(bondId);

        mockMvc.perform(post("/api/v1/analytics/duration")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(analyticsPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.macaulayDuration").isNumber())
                .andExpect(jsonPath("$.modifiedDuration").isNumber());

        mockMvc.perform(post("/api/v1/analytics/convexity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(analyticsPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.convexity").isNumber());

        String sensitivityPayload = """
                {
                  "bondId": "%s",
                  "yield": 0.055,
                  "shockBpsList": [-50, 0, 50]
                }
                """.formatted(bondId);

        mockMvc.perform(post("/api/v1/analytics/sensitivity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sensitivityPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scenarios.length()").value(3));

        // 7. Bulk pricing with 1 valid + 1 missing bondId
        String bulkPayload = """
                {
                  "items": [
                    { "bondId": "%s", "yield": 0.055 },
                    { "bondId": "99999999-9999-9999-9999-999999999999", "yield": 0.055 }
                  ]
                }
                """.formatted(bondId);

        mockMvc.perform(post("/api/v1/pricing/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bulkPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.results[0].status").value("SUCCESS"))
                .andExpect(jsonPath("$.results[1].status").value("FAILED"));

        // 8. Price using persisted seeded USD yield-curve snapshot
        String snapshotPricePayload = """
                {
                  "bondId": "%s",
                  "snapshotId": "22222222-2222-2222-2222-222222222201"
                }
                """.formatted(bondId);

        mockMvc.perform(post("/api/v1/pricing/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(snapshotPricePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleanPrice").isNumber());
    }

    @Test
    void invalidInputs_areRejectedWithStructuredError() throws Exception {
        String invalidBond = """
                {
                  "bondCode": "INVALID",
                  "faceValue": -100,
                  "couponRate": 0.05,
                  "couponFrequency": "ANNUAL",
                  "issueDate": "2026-01-15",
                  "maturityDate": "2025-01-15",
                  "settlementDate": "2025-06-15",
                  "currency": "USD",
                  "dayCountConvention": "ACT_365_FIXED"
                }
                """;

        mockMvc.perform(post("/api/v1/bonds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBond))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").exists());
    }
}
