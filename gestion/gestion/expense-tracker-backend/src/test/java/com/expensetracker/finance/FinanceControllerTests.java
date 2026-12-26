package com.expensetracker.finance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "legacy-data@invalid.invalid")
@Transactional
class FinanceControllerTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void managesCategoriesAndProtectsUniqueNames() throws Exception {
        long id = createCategory(" Courses ", "expense");
        mvc.perform(get("/api/categories/" + id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Courses"));
        mvc.perform(get("/api/categories"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(post("/api/categories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("courses", "expense")))
                .andExpect(status().isConflict());
        createCategory("courses", "income");
        mvc.perform(put("/api/categories/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("Alimentation", "expense")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Alimentation"));
        mvc.perform(delete("/api/categories/" + id).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/categories/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/categories/" + id).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void managesTransactionsAndProtectsTheirCategory() throws Exception {
        long categoryId = createCategory("Courses", "expense");
        long incomeId = createCategory("Salaire", "income");
        String transaction = transactionJson(categoryId, "expense", "12.50", "2026-12-01");
        long id = id(mvc.perform(post("/api/transactions").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(transaction)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(categoryId)).andReturn());
        mvc.perform(get("/api/transactions/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Courses"))
                .andExpect(jsonPath("$.amount").value(12.50))
                .andExpect(jsonPath("$.notes").doesNotExist())
                .andExpect(jsonPath("$.date").value("2026-12-01"));
        mvc.perform(get("/api/transactions")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(delete("/api/categories/" + categoryId).with(csrf())).andExpect(status().isConflict());
        mvc.perform(put("/api/categories/" + categoryId).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("Courses", "income")))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/transactions/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson(incomeId, "expense", "5", "2026-12-02")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/transactions/" + id).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson(incomeId, "income", "5", "2026-12-02")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(incomeId));
        mvc.perform(delete("/api/categories/" + categoryId).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/transactions/" + id).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/transactions/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/categories/" + incomeId).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void upsertsMonthlyBudgetsAndProtectsTheirCategory() throws Exception {
        long categoryId = createCategory("Courses", "expense");
        long incomeId = createCategory("Salaire", "income");
        long budgetId = id(mvc.perform(put("/api/budgets").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(budgetJson(categoryId, "2026-12", "100")))
                .andExpect(status().isOk()).andReturn());
        mvc.perform(put("/api/budgets").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(budgetJson(categoryId, "2026-12", "250.50")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(budgetId))
                .andExpect(jsonPath("$.limit").value(250.50));
        mvc.perform(get("/api/budgets")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/budgets/" + budgetId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-12"));
        mvc.perform(put("/api/budgets").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(budgetJson(incomeId, "2026-12", "100")))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/categories/" + categoryId).with(csrf())).andExpect(status().isConflict());
        mvc.perform(put("/api/categories/" + categoryId).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson("Courses", "income")))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/budgets/" + budgetId).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/budgets/" + budgetId)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/categories/" + categoryId).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void rejectsInvalidInputAndMissingReferences() throws Exception {
        long categoryId = createCategory("Courses", "expense");
        String[] invalidCategories = {
                categoryJson(" ", "expense"), categoryJson("Courses", "other"),
                "{\"name\":\"Autre\",\"type\":\"expense\",\"color\":\"red\",\"icon\":\"cart\"}",
                "{\"name\":\"Autre\",\"type\":\"expense\",\"color\":\"#123456\",\"icon\":\"\"}"
        };
        for (String body : invalidCategories) {
            mvc.perform(post("/api/categories").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        String[] invalidTransactions = {
                transactionJson(categoryId, "expense", "0", "2026-12-01"),
                transactionJson(categoryId, "expense", "1.001", "2026-12-01"),
                transactionJson(categoryId, "expense", "1", "2026-02-30"),
                transactionJson(categoryId, "other", "1", "2026-12-01")
        };
        for (String body : invalidTransactions) {
            mvc.perform(post("/api/transactions").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        String[] invalidBudgets = {
                budgetJson(categoryId, "0000-01", "1"),
                budgetJson(categoryId, "2026-13", "1"),
                budgetJson(categoryId, "2026-01", "0"),
                budgetJson(categoryId, "2026-01", "1.001"),
                budgetJson(categoryId, "2026-01", "1000000000")
        };
        for (String body : invalidBudgets) {
            mvc.perform(put("/api/budgets").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/transactions").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(transactionJson(999999, "expense", "1", "2026-01-01")))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/budgets").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(budgetJson(999999, "2026-01", "1")))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/transactions")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/budgets")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private long createCategory(String name, String type) throws Exception {
        return id(mvc.perform(post("/api/categories").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(categoryJson(name, type)))
                .andExpect(status().isCreated()).andReturn());
    }

    private long id(MvcResult result) throws Exception {
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private String categoryJson(String name, String type) {
        return "{\"name\":\"" + name + "\",\"type\":\"" + type
                + "\",\"color\":\"#123456\",\"icon\":\"cart\"}";
    }

    private String transactionJson(long categoryId, String type, String amount, String date) {
        return "{\"description\":\" Courses \",\"categoryId\":" + categoryId
                + ",\"type\":\"" + type + "\",\"amount\":" + amount + ",\"date\":\"" + date + "\"}";
    }

    private String budgetJson(long categoryId, String month, String limit) {
        return "{\"categoryId\":" + categoryId + ",\"month\":\"" + month + "\",\"limit\":" + limit + "}";
    }
}
