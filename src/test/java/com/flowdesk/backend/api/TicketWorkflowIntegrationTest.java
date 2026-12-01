package com.flowdesk.backend.api;

import com.flowdesk.backend.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TicketWorkflowIntegrationTest extends IntegrationTest {

    private TestUser employee;
    private TestUser agent;
    private TestUser manager;

    @BeforeEach
    void setUp() throws Exception {
        employee = createUser("EMPLOYEE");
        agent = createUser("AGENT");
        manager = createUser("MANAGER");
    }

    @Test
    void fullTicketLifecycle() throws Exception {
        long id = createTicket(employee, "Laptop does not boot", "HIGH");

        perform(patch("/api/tickets/" + id + "/status"), agent, "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.id").value(agent.id().intValue()));

        perform(post("/api/tickets/" + id + "/comments"), agent,
                "{\"body\":\"Probably the SSD\",\"internal\":true}")
                .andExpect(status().isCreated());
        perform(post("/api/tickets/" + id + "/comments"), agent,
                "{\"body\":\"Can you bring it to the IT office?\"}")
                .andExpect(status().isCreated());
        perform(patch("/api/tickets/" + id + "/status"), agent, "{\"status\":\"PENDING\"}")
                .andExpect(status().isOk());

        perform(get("/api/tickets/" + id + "/comments"), employee)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].internal").value(false));
        perform(get("/api/tickets/" + id + "/comments"), agent).andExpect(jsonPath("$", hasSize(2)));
        perform(get("/api/tickets/" + id + "/history"), employee)
                .andExpect(jsonPath("$[?(@.newValue == 'internal')]", hasSize(0)));
        perform(get("/api/tickets/" + id + "/history"), agent)
                .andExpect(jsonPath("$[?(@.newValue == 'internal')]", hasSize(1)));

        perform(post("/api/tickets/" + id + "/comments"), employee, "{\"body\":\"Dropped it off\"}")
                .andExpect(status().isCreated());
        perform(get("/api/tickets/" + id), employee).andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        perform(post("/api/tickets/" + id + "/interventions"), agent,
                "{\"description\":\"Replaced SSD and reinstalled OS\",\"timeSpentMinutes\":90}")
                .andExpect(status().isCreated());

        perform(patch("/api/tickets/" + id + "/status"), agent, "{\"status\":\"RESOLVED\"}")
                .andExpect(status().isBadRequest());
        perform(patch("/api/tickets/" + id + "/status"), agent,
                "{\"status\":\"RESOLVED\",\"resolution\":\"SSD replaced\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty());

        perform(get("/api/tickets/" + id), employee)
                .andExpect(jsonPath("$.actions.transitions", containsInAnyOrder("OPEN", "CLOSED")));
        perform(patch("/api/tickets/" + id + "/status"), employee, "{\"status\":\"CLOSED\"}")
                .andExpect(status().isOk());

        perform(post("/api/tickets/" + id + "/comments"), employee, "{\"body\":\"One more thing\"}")
                .andExpect(status().isForbidden());
        perform(patch("/api/tickets/" + id + "/status"), manager, "{\"status\":\"OPEN\"}")
                .andExpect(status().isBadRequest());

        perform(get("/api/tickets/" + id + "/history"), employee)
                .andExpect(jsonPath("$[0].type").value("CREATED"))
                .andExpect(jsonPath("$[*].type", hasItems("ASSIGNED", "STATUS_CHANGED", "COMMENTED", "INTERVENTION_LOGGED")))
                .andExpect(jsonPath("$[-1].newValue").value("CLOSED"));
    }

    @Test
    void employeesOnlySeeTheirOwnTickets() throws Exception {
        long id = createTicket(employee, "Need Photoshop licence", "LOW");
        TestUser other = createUser("EMPLOYEE");

        perform(get("/api/tickets/" + id), other).andExpect(status().isNotFound());
        perform(get("/api/tickets"), other).andExpect(jsonPath("$.totalElements").value(0));
        perform(get("/api/tickets").param("search", "FD-" + id), agent)
                .andExpect(jsonPath("$.content[0].id").value((int) id));
    }

    @Test
    void assignmentRules() throws Exception {
        long id = createTicket(employee, "Wifi drops", "MEDIUM");

        perform(patch("/api/tickets/" + id + "/assignee"), agent, "{\"assigneeId\":" + manager.id() + "}")
                .andExpect(status().isForbidden());
        perform(patch("/api/tickets/" + id + "/assignee"), manager, "{\"assigneeId\":" + employee.id() + "}")
                .andExpect(status().isBadRequest());
        perform(patch("/api/tickets/" + id + "/assignee"), manager, "{\"assigneeId\":" + agent.id() + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.id").value(agent.id().intValue()));
        perform(get("/api/tickets").param("assignedToMe", "true"), agent)
                .andExpect(jsonPath("$.content[*].id", hasItem((int) id)));
        perform(patch("/api/tickets/" + id + "/assignee"), agent, "{\"assigneeId\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void employeeCannotEscalatePriority() throws Exception {
        long id = createTicket(employee, "Mouse broken", "LOW");
        String update = """
                {"title":"Mouse broken","description":"desc","type":"INCIDENT","category":"HARDWARE","priority":"%s"}""";

        perform(put("/api/tickets/" + id), employee, update.formatted("CRITICAL")).andExpect(status().isForbidden());
        perform(put("/api/tickets/" + id), employee, update.formatted("LOW")).andExpect(status().isOk());
        perform(put("/api/tickets/" + id), agent, update.formatted("HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void searchFiltersAndSortsByPriority() throws Exception {
        TestUser requester = createUser("EMPLOYEE");
        createTicket(requester, "Low one", "LOW");
        createTicket(requester, "Critical one", "CRITICAL");
        createTicket(requester, "Medium one", "MEDIUM");

        perform(get("/api/tickets").param("requesterId", requester.id().toString()).param("sort", "priority,desc"), agent)
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[*].priority", contains("CRITICAL", "MEDIUM", "LOW")));
        perform(get("/api/tickets").param("requesterId", requester.id().toString())
                .param("priority", "LOW", "MEDIUM").param("status", "OPEN"), agent)
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    private long createTicket(TestUser user, String title, String priority) throws Exception {
        String body = perform(post("/api/tickets"), user, """
                {"title":"%s","description":"Details","type":"INCIDENT","category":"HARDWARE","priority":"%s"}
                """.formatted(title, priority))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");
        return id.longValue();
    }
}
