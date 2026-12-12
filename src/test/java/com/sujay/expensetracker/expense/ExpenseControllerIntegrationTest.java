package com.sujay.expensetracker.expense;

import com.jayway.jsonpath.JsonPath;
import com.sujay.expensetracker.TestAuth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ExpenseControllerIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = TestAuth.registerAndGetToken(mvc); // fresh user = empty expense list per test
    }

    @Test
    void fullCrudLifecycle() throws Exception {
        String location = mvc.perform(post("/api/expenses").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson("Groceries", "54.20", "FOOD", "2026-01-10")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/expenses/")))
                .andExpect(jsonPath("$.title").value("Groceries"))
                .andExpect(jsonPath("$.amount").value(54.20))
                .andReturn().getResponse().getHeader(HttpHeaders.LOCATION);
        String path = location.substring(location.indexOf("/api/expenses/"));

        mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("FOOD"));

        mvc.perform(put(path).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson("Groceries + snacks", "60.00", "FOOD", "2026-01-10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Groceries + snacks"))
                .andExpect(jsonPath("$.amount").value(60.00));

        mvc.perform(delete(path).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isNoContent());

        mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/expenses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Missing or invalid token"));
    }

    @Test
    void requestsWithInvalidTokenAreRejected() throws Exception {
        mvc.perform(get("/api/expenses").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usersCannotSeeOrChangeEachOthersExpenses() throws Exception {
        long id = createExpense(token, "Rent", "800.00", "HOUSING", "2026-01-01");
        String otherToken = TestAuth.registerAndGetToken(mvc);

        mvc.perform(get("/api/expenses/" + id).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(otherToken)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/expenses/" + id).header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(otherToken)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/expenses").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(otherToken)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void invalidExpenseReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/expenses").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","amount":-5,"category":"FOOD","date":"2999-01-01"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                .andExpect(jsonPath("$.fieldErrors.date").exists());
    }

    @Test
    void listIsPaginatedAndSorted() throws Exception {
        for (int day = 1; day <= 5; day++) {
            createExpense(token, "Coffee " + day, day + ".00", "FOOD", "2026-01-0" + day);
        }

        mvc.perform(get("/api/expenses?page=0&size=2&sort=date,desc")
                        .header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].title").value("Coffee 5"))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.first").value(true));

        mvc.perform(get("/api/expenses?page=2&size=2&sort=amount,asc")
                        .header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Coffee 5"))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void listFiltersByCategoryDateAmountAndText() throws Exception {
        createExpense(token, "Pizza night", "25.00", "FOOD", "2026-01-05");
        createExpense(token, "Bus pass", "40.00", "TRANSPORT", "2026-01-06");
        createExpense(token, "Sushi", "60.00", "FOOD", "2026-02-10");
        createExpense(token, "Cinema", "15.00", "ENTERTAINMENT", "2026-02-11");

        expectTitles("category=FOOD", "Sushi", "Pizza night");
        expectTitles("startDate=2026-02-01&endDate=2026-02-28", "Cinema", "Sushi");
        expectTitles("minAmount=20&maxAmount=50", "Bus pass", "Pizza night");
        expectTitles("q=PIZZA", "Pizza night");
        expectTitles("category=FOOD&minAmount=30", "Sushi");
    }

    @Test
    void unknownSortFieldAndBadFilterValuesReturn400() throws Exception {
        mvc.perform(get("/api/expenses?sort=password").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/expenses?category=NOT_A_CATEGORY").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/expenses?startDate=2026-02-01&endDate=2026-01-01")
                        .header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pageSizeIsCappedAt100() throws Exception {
        mvc.perform(get("/api/expenses?size=1000").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void summaryGroupsTotalsByCategory() throws Exception {
        createExpense(token, "Lunch", "10.00", "FOOD", "2026-03-01");
        createExpense(token, "Dinner", "20.50", "FOOD", "2026-03-02");
        createExpense(token, "Taxi", "15.00", "TRANSPORT", "2026-03-03");
        createExpense(token, "Out of range", "999.00", "FOOD", "2026-04-01");

        mvc.perform(get("/api/expenses/summary?startDate=2026-03-01&endDate=2026-03-31")
                        .header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(45.50))
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.byCategory[0].category").value("FOOD"))
                .andExpect(jsonPath("$.byCategory[0].total").value(30.50))
                .andExpect(jsonPath("$.byCategory[1].category").value("TRANSPORT"));
    }

    private void expectTitles(String query, String... titles) throws Exception {
        var result = mvc.perform(get("/api/expenses?sort=date,desc&" + query)
                        .header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(titles.length)));
        for (int i = 0; i < titles.length; i++) {
            result.andExpect(jsonPath("$.content[" + i + "].title").value(titles[i]));
        }
    }

    private long createExpense(String jwt, String title, String amount, String category, String date) throws Exception {
        String response = mvc.perform(post("/api/expenses").header(HttpHeaders.AUTHORIZATION, TestAuth.bearer(jwt))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expenseJson(title, amount, category, date)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private static String expenseJson(String title, String amount, String category, String date) {
        return """
                {"title":"%s","amount":%s,"category":"%s","date":"%s"}""".formatted(title, amount, category, date);
    }
}
