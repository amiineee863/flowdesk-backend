package com.flowdesk.backend.api;

import com.flowdesk.backend.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTest {

    @Test
    void registerGivesEmployeeRoleAndToken() throws Exception {
        String email = uniqueEmail("New.User");
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"New","lastName":"User","email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.user.roles[0]").value("EMPLOYEE"));

        String token = login(email.toUpperCase(), "password123");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isArray());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String json = """
                {"firstName":"A","lastName":"B","email":"%s","password":"password123"}
                """.formatted(ADMIN_EMAIL);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidPayloadReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists());
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(ADMIN_EMAIL)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/tickets").header("Authorization", "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledUserLosesAccessImmediately() throws Exception {
        TestUser user = createUser("EMPLOYEE");
        perform(get("/api/auth/me"), user).andExpect(status().isOk());

        perform(put("/api/users/" + user.id()), adminUser(), """
                {"firstName":"Test","lastName":"User","email":"%s","roles":["EMPLOYEE"],"enabled":false}
                """.formatted(user.email()))
                .andExpect(status().isOk());

        perform(get("/api/auth/me"), user).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.email(), PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanChangeOwnPassword() throws Exception {
        TestUser user = createUser("EMPLOYEE");
        perform(put("/api/auth/me/password"), user, """
                {"currentPassword":"wrong-one","newPassword":"new-password-1"}""")
                .andExpect(status().isBadRequest());
        perform(put("/api/auth/me/password"), user, """
                {"currentPassword":"%s","newPassword":"new-password-1"}""".formatted(PASSWORD))
                .andExpect(status().isNoContent());
        login(user.email(), "new-password-1");
    }

    private TestUser adminUser() throws Exception {
        return new TestUser(null, ADMIN_EMAIL, adminToken());
    }
}
