package com.flowdesk.backend.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.password=test",
        "flowdesk.jwt.secret=dGVzdC1zZWNyZXQtdGhhdC1pcy1sb25nLWVub3VnaC1mb3ItaHMyNTYtc2lnbmluZw==",
        "flowdesk.bootstrap.admin-email=" + IntegrationTest.ADMIN_EMAIL,
        "flowdesk.bootstrap.admin-password=" + IntegrationTest.ADMIN_PASSWORD
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    protected static final String ADMIN_EMAIL = "admin@flowdesk.test";
    protected static final String ADMIN_PASSWORD = "admin-password";
    protected static final String PASSWORD = "password123";

    @Autowired
    protected MockMvc mvc;

    protected String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@flowdesk.test";
    }

    protected TestUser createUser(String role) throws Exception {
        String email = uniqueEmail(role.toLowerCase());
        String body = mvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Test","lastName":"%s","email":"%s","password":"%s","roles":["%s"]}
                                """.formatted(role, email, PASSWORD, role)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        return new TestUser(id.longValue(), email, login(email, PASSWORD));
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, TestUser user) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + user.token()));
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, TestUser user, String json) throws Exception {
        return perform(request.contentType(MediaType.APPLICATION_JSON).content(json), user);
    }

    public record TestUser(Long id, String email, String token) {
    }
}
