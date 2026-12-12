package com.sujay.expensetracker;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers shared by the integration tests. */
public final class TestAuth {

    private TestAuth() {
    }

    public static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    /** Registers a new user and returns its JWT. */
    public static String registerAndGetToken(MockMvc mvc) throws Exception {
        String body = """
                {"name":"Test User","email":"%s","password":"Password123"}""".formatted(uniqueEmail());
        String response = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }
}
