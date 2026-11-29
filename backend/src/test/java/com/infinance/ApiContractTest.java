package com.infinance;

import tools.jackson.databind.ObjectMapper;
import com.infinance.investing.dto.SipRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiContractTest {

    @Autowired MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void sipContractContainsProjectionAndAssumptions() throws Exception {
        SipRequest request = SipRequest.builder()
                .monthlyInvestment(new BigDecimal("1000"))
                .investmentHorizonYears(3)
                .expectedAnnualReturn(new BigDecimal("10"))
                .annualStepUpPercent(BigDecimal.ZERO)
                .riskProfile("MODERATE")
                .build();

        mockMvc.perform(post("/api/v1/investing/sip")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalInvested").isNumber())
                .andExpect(jsonPath("$.maturityCorpus").isNumber())
                .andExpect(jsonPath("$.estimatedReturns").isNumber())
                .andExpect(jsonPath("$.yearlyBreakdown", hasSize(3)))
                .andExpect(jsonPath("$.assumptions.financialYear").isString());
    }

    @Test
    void taxSlabsContractReturnsConfiguredRegimes() throws Exception {
        mockMvc.perform(get("/api/v1/tax/slabs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newRegime", hasSize(7)))
                .andExpect(jsonPath("$.oldRegime").isArray())
                .andExpect(jsonPath("$.newRegime[0].ratePercent").isNumber())
                .andExpect(jsonPath("$.oldRegime[0].displayRange").isString());
    }

    @Test
    void beginnerBudgetEndpointIsPublicAndResponds() throws Exception {
        var body = "{\"monthlyIncome\":80000,\"essentialExpenses\":35000," +
                   "\"discretionaryExpenses\":20000,\"savingsAndInvestments\":15000}";
        mockMvc.perform(post("/api/v1/beginner/budget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").isString())
                .andExpect(jsonPath("$.disclaimer").isString());
    }

    @Test
    void invalidSipContractUsesStructuredValidationError() throws Exception {
        mockMvc.perform(post("/api/v1/investing/sip")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"monthlyInvestment\":50,\"investmentHorizonYears\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("VALIDATION_FAILED")))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }
}
