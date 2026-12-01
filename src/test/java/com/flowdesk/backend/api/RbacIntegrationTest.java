package com.flowdesk.backend.api;

import com.flowdesk.backend.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RbacIntegrationTest extends IntegrationTest {

    @Test
    void employeeCannotManageUsers() throws Exception {
        TestUser employee = createUser("EMPLOYEE");
        perform(get("/api/users"), employee).andExpect(status().isForbidden());
        perform(post("/api/users"), employee, """
                {"firstName":"X","lastName":"Y","email":"x@y.z","password":"password123","roles":["ADMIN"]}""")
                .andExpect(status().isForbidden());
    }

    @Test
    void agentCanListUsersButNotCreateThem() throws Exception {
        TestUser agent = createUser("AGENT");
        perform(get("/api/users").param("role", "AGENT"), agent)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].email", hasItem(agent.email())));
        perform(post("/api/users"), agent, """
                {"firstName":"X","lastName":"Y","email":"x@y.z","password":"password123","roles":["AGENT"]}""")
                .andExpect(status().isForbidden());
    }

    @Test
    void dashboardRequiresPermission() throws Exception {
        perform(get("/api/dashboard/summary"), createUser("AGENT")).andExpect(status().isForbidden());
        perform(get("/api/dashboard/summary"), createUser("MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.active").isNumber());
    }

    @Test
    void adminCannotLockThemselvesOut() throws Exception {
        TestUser admin = new TestUser(null, ADMIN_EMAIL, adminToken());
        String me = perform(get("/api/auth/me"), admin).andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(me, "$.id");

        perform(put("/api/users/" + id), admin, """
                {"firstName":"System","lastName":"Administrator","email":"%s","roles":["AGENT"],"enabled":true}
                """.formatted(ADMIN_EMAIL))
                .andExpect(status().isBadRequest());

        String roles = perform(get("/api/roles"), admin).andReturn().getResponse().getContentAsString();
        List<Number> adminRoleIds = JsonPath.read(roles, "$[?(@.name == 'ADMIN')].id");
        Number adminRoleId = adminRoleIds.getFirst();
        perform(put("/api/roles/" + adminRoleId + "/permissions"), admin, "{\"permissions\":[\"TICKET_READ_ALL\"]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void permissionChangesApplyWithoutNewToken() throws Exception {
        TestUser admin = new TestUser(null, ADMIN_EMAIL, adminToken());
        TestUser employee = createUser("EMPLOYEE");
        perform(get("/api/users"), employee).andExpect(status().isForbidden());

        perform(put("/api/users/" + employee.id()), admin, """
                {"firstName":"Test","lastName":"Promoted","email":"%s","roles":["MANAGER"],"enabled":true}
                """.formatted(employee.email()))
                .andExpect(status().isOk());

        perform(get("/api/users"), employee).andExpect(status().isOk());
    }
}
