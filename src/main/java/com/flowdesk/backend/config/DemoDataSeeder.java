package com.flowdesk.backend.config;

import com.flowdesk.backend.entity.*;
import com.flowdesk.backend.repository.RoleRepository;
import com.flowdesk.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

@Component
@Profile("demo")
@Order(10)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String PASSWORD = "demo1234";

    private record Sample(String title, String description, TicketType type, TicketCategory category) {
    }

    private static final List<Sample> SAMPLES = List.of(
            new Sample("VPN disconnects every few minutes", "Since this morning the VPN drops roughly every 5 minutes when working from home.", TicketType.INCIDENT, TicketCategory.NETWORK),
            new Sample("Laptop will not boot", "Black screen after the manufacturer logo, fans keep spinning.", TicketType.INCIDENT, TicketCategory.HARDWARE),
            new Sample("Access to finance shared drive", "I joined the finance team and need read/write access to the shared drive.", TicketType.SERVICE_REQUEST, TicketCategory.ACCESS),
            new Sample("Outlook keeps asking for password", "Outlook prompts for credentials several times a day even after entering them.", TicketType.INCIDENT, TicketCategory.EMAIL),
            new Sample("Install Visual Studio Code", "Please install VS Code with the Java extension pack on my workstation.", TicketType.SERVICE_REQUEST, TicketCategory.SOFTWARE),
            new Sample("Printer on 2nd floor jams", "The HP printer near the meeting room jams on every double sided print.", TicketType.INCIDENT, TicketCategory.HARDWARE),
            new Sample("New employee onboarding kit", "New hire starting Monday needs a laptop, badge and accounts.", TicketType.SERVICE_REQUEST, TicketCategory.HARDWARE),
            new Sample("Wifi very slow in open space", "Speed tests show less than 2 Mbps in the open space since yesterday.", TicketType.INCIDENT, TicketCategory.NETWORK),
            new Sample("Reset MFA device", "I changed phones and can no longer approve sign in requests.", TicketType.SERVICE_REQUEST, TicketCategory.ACCESS),
            new Sample("ERP client crashes on export", "The ERP desktop client crashes when exporting the monthly report to Excel.", TicketType.INCIDENT, TicketCategory.SOFTWARE),
            new Sample("Shared mailbox for support team", "We need a shared mailbox support@ with access for 4 people.", TicketType.SERVICE_REQUEST, TicketCategory.EMAIL),
            new Sample("Second monitor not detected", "The docking station does not detect the second screen anymore.", TicketType.INCIDENT, TicketCategory.HARDWARE),
            new Sample("License for Adobe Acrobat Pro", "Need to edit and sign PDF contracts, requesting an Acrobat Pro licence.", TicketType.SERVICE_REQUEST, TicketCategory.SOFTWARE),
            new Sample("Cannot reach intranet", "The intranet returns a timeout from my workstation but works on my phone.", TicketType.INCIDENT, TicketCategory.NETWORK),
            new Sample("Phishing email received", "Got an email asking to confirm my password on a strange site. Did not click.", TicketType.INCIDENT, TicketCategory.EMAIL),
            new Sample("Keyboard keys not working", "Several keys on my laptop keyboard stopped responding.", TicketType.INCIDENT, TicketCategory.HARDWARE),
            new Sample("Remove access for departed employee", "Please disable all accounts for an employee who left on Friday.", TicketType.SERVICE_REQUEST, TicketCategory.ACCESS),
            new Sample("Teams calls have no audio", "Other participants cannot hear me in Teams, the headset works elsewhere.", TicketType.INCIDENT, TicketCategory.SOFTWARE)
    );

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcClient jdbc;

    public DemoDataSeeder(UserRepository userRepository, RoleRepository roleRepository,
                          PasswordEncoder passwordEncoder, JdbcClient jdbc) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (jdbc.sql("SELECT count(*) FROM tickets").query(Long.class).single() > 0) {
            return;
        }
        Random random = new Random(42);
        user("Nadia", "Haddad", "MANAGER");
        List<User> agents = List.of(user("Karim", "Mansouri", "AGENT"), user("Julie", "Moreau", "AGENT"),
                user("Yanis", "Belkacem", "AGENT"));
        List<User> employees = List.of(user("Sara", "Benali", "EMPLOYEE"), user("Thomas", "Petit", "EMPLOYEE"),
                user("Lina", "Cherif", "EMPLOYEE"), user("Hugo", "Lambert", "EMPLOYEE"),
                user("Ines", "Rahmani", "EMPLOYEE"));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        TicketPriority[] priorities = {TicketPriority.LOW, TicketPriority.MEDIUM, TicketPriority.MEDIUM,
                TicketPriority.HIGH, TicketPriority.CRITICAL};

        for (int i = 0; i < 60; i++) {
            Sample sample = SAMPLES.get(random.nextInt(SAMPLES.size()));
            User requester = employees.get(random.nextInt(employees.size()));
            TicketPriority priority = priorities[random.nextInt(priorities.length)];
            TicketStatus status = pickStatus(random);
            long targetMinutes = priority.resolutionTarget().toMinutes();
            OffsetDateTime createdAt = status.isActive() && random.nextInt(4) > 0
                    ? now.minusMinutes(1 + (long) (random.nextDouble() * targetMinutes * 0.9))
                    : now.minusHours(random.nextInt(30 * 24) + 1);
            OffsetDateTime dueAt = createdAt.plus(priority.resolutionTarget());
            User assignee = status == TicketStatus.OPEN && random.nextInt(3) > 0
                    ? null
                    : agents.get(random.nextInt(agents.size()));

            OffsetDateTime resolvedAt = null;
            OffsetDateTime closedAt = null;
            String resolution = null;
            if (status == TicketStatus.RESOLVED || status == TicketStatus.CLOSED) {
                long minutes = (long) (targetMinutes * (0.2 + random.nextDouble() * 1.1));
                resolvedAt = createdAt.plusMinutes(minutes);
                if (resolvedAt.isAfter(now)) {
                    resolvedAt = now.minusMinutes(random.nextInt(60) + 1);
                }
                resolution = "Issue fixed and confirmed with the requester.";
                if (status == TicketStatus.CLOSED) {
                    closedAt = resolvedAt.plusHours(random.nextInt(48) + 1);
                    if (closedAt.isAfter(now)) {
                        closedAt = now;
                    }
                }
            }
            OffsetDateTime updatedAt = closedAt != null ? closedAt : resolvedAt != null ? resolvedAt
                    : createdAt.plusMinutes(random.nextInt(120));
            if (updatedAt.isAfter(now)) {
                updatedAt = now;
            }

            Long ticketId = jdbc.sql("""
                            INSERT INTO tickets (title, description, type, category, priority, status, requester_id,
                              assignee_id, resolution, due_at, created_at, updated_at, resolved_at, closed_at)
                            VALUES (:title, :description, :type, :category, :priority, :status, :requester,
                              :assignee, :resolution, :dueAt, :createdAt, :updatedAt, :resolvedAt, :closedAt)
                            RETURNING id
                            """)
                    .param("title", sample.title())
                    .param("description", sample.description())
                    .param("type", sample.type().name())
                    .param("category", sample.category().name())
                    .param("priority", priority.name())
                    .param("status", status.name())
                    .param("requester", requester.getId())
                    .param("assignee", assignee == null ? null : assignee.getId())
                    .param("resolution", resolution)
                    .param("dueAt", dueAt)
                    .param("createdAt", createdAt)
                    .param("updatedAt", updatedAt)
                    .param("resolvedAt", resolvedAt)
                    .param("closedAt", closedAt)
                    .query(Long.class).single();

            history(ticketId, requester, TicketEventType.CREATED, null, null, createdAt);
            if (assignee != null) {
                OffsetDateTime at = createdAt.plusMinutes(10 + random.nextInt(50));
                history(ticketId, assignee, TicketEventType.ASSIGNED, null, assignee.getFullName(), at);
                if (status != TicketStatus.OPEN) {
                    history(ticketId, assignee, TicketEventType.STATUS_CHANGED, "OPEN", "IN_PROGRESS", at);
                    comment(ticketId, assignee, "I'm looking into it, I'll keep you posted.", false, at.plusMinutes(5));
                    if (random.nextBoolean()) {
                        comment(ticketId, assignee, "Checked the logs, likely related to last week's update.", true, at.plusMinutes(20));
                    }
                    intervention(ticketId, assignee, "Remote diagnosis and first troubleshooting steps.",
                            15 + random.nextInt(6) * 15, at.plusMinutes(30));
                }
                if (status == TicketStatus.PENDING) {
                    history(ticketId, assignee, TicketEventType.STATUS_CHANGED, "IN_PROGRESS", "PENDING", at.plusMinutes(40));
                    comment(ticketId, assignee, "Could you tell me when the problem started exactly?", false, at.plusMinutes(40));
                }
                if (resolvedAt != null) {
                    history(ticketId, assignee, TicketEventType.STATUS_CHANGED, "IN_PROGRESS", "RESOLVED", resolvedAt);
                }
                if (closedAt != null) {
                    history(ticketId, requester, TicketEventType.STATUS_CHANGED, "RESOLVED", "CLOSED", closedAt);
                }
            }
        }
        log.info("Demo data loaded: {} users and 60 tickets (password for all demo users: {})", 9, PASSWORD);
    }

    private static TicketStatus pickStatus(Random random) {
        int roll = random.nextInt(100);
        return roll < 15 ? TicketStatus.OPEN : roll < 30 ? TicketStatus.IN_PROGRESS
                : roll < 38 ? TicketStatus.PENDING : roll < 58 ? TicketStatus.RESOLVED : TicketStatus.CLOSED;
    }

    private User user(String first, String last, String role) {
        String email = (first + "." + last).toLowerCase() + "@flowdesk.local";
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFirstName(first);
            user.setLastName(last);
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(PASSWORD));
            user.getRoles().add(roleRepository.findByName(role).orElseThrow());
            return userRepository.save(user);
        });
    }

    private void history(Long ticketId, User actor, TicketEventType type, String oldValue, String newValue,
                         OffsetDateTime at) {
        jdbc.sql("""
                        INSERT INTO ticket_history (ticket_id, actor_id, event_type, old_value, new_value, created_at)
                        VALUES (?, ?, ?, ?, ?, ?)""")
                .params(ticketId, actor.getId(), type.name(), oldValue, newValue, at)
                .update();
    }

    private void comment(Long ticketId, User author, String body, boolean internal, OffsetDateTime at) {
        jdbc.sql("INSERT INTO ticket_comments (ticket_id, author_id, body, internal, created_at) VALUES (?, ?, ?, ?, ?)")
                .params(ticketId, author.getId(), body, internal, at)
                .update();
    }

    private void intervention(Long ticketId, User agent, String description, int minutes, OffsetDateTime at) {
        jdbc.sql("""
                        INSERT INTO ticket_interventions (ticket_id, agent_id, description, time_spent_minutes, performed_at, created_at)
                        VALUES (?, ?, ?, ?, ?, ?)""")
                .params(ticketId, agent.getId(), description, minutes, at, at)
                .update();
    }
}
