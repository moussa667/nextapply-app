package com.nextapply.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nextapply.auth.dto.AuthResponse;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    private static final String INTEGRATION_EMAIL_SUFFIX = "@integration.nextapply.test";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void cleanupIntegrationUsers() {
        String pattern = "%" + INTEGRATION_EMAIL_SUFFIX;

        jdbcTemplate.update(
                """
                delete from action_reminders
                where action_id in (
                    select aa.id
                    from application_actions aa
                    join applications a on aa.application_id = a.id
                    join users u on a.user_id = u.id
                    where u.email like ?
                )
                """,
                pattern
        );
        jdbcTemplate.update(
                """
                delete from application_actions
                where application_id in (
                    select a.id
                    from applications a
                    join users u on a.user_id = u.id
                    where u.email like ?
                )
                """,
                pattern
        );
        jdbcTemplate.update(
                """
                delete from application_contacts
                where application_id in (
                    select a.id
                    from applications a
                    join users u on a.user_id = u.id
                    where u.email like ?
                )
                """,
                pattern
        );
        jdbcTemplate.update(
                """
                delete from application_status_history
                where application_id in (
                    select a.id
                    from applications a
                    join users u on a.user_id = u.id
                    where u.email like ?
                )
                or changed_by_user_id in (
                    select id from users where email like ?
                )
                """,
                pattern,
                pattern
        );
        jdbcTemplate.update(
                "delete from refresh_tokens where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                "delete from password_reset_tokens where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                "delete from email_verification_tokens where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                "delete from message_templates where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                "update candidate_cvs set last_analysis_run_id = null where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                """
                delete from cv_analysis_runs
                where user_id in (select id from users where email like ?)
                   or cv_id in (
                       select id from candidate_cvs where user_id in (select id from users where email like ?)
                   )
                """,
                pattern,
                pattern
        );
        jdbcTemplate.update(
                "delete from candidate_cvs where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                """
                delete from admin_email_logs
                where target_user_id in (select id from users where email like ?)
                   or sent_by_user_id in (select id from users where email like ?)
                """,
                pattern,
                pattern
        );
        jdbcTemplate.update(
                "delete from admin_audit_logs where admin_user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update(
                "delete from applications where user_id in (select id from users where email like ?)",
                pattern
        );
        jdbcTemplate.update("delete from users where email like ?", pattern);
    }

    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + INTEGRATION_EMAIL_SUFFIX;
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    protected <T> T read(MvcResult result, Class<T> targetType) throws Exception {
        return objectMapper.copy()
                .registerModule(new JavaTimeModule())
                .readValue(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                targetType
        );
    }

    protected <T> List<T> readList(MvcResult result, TypeReference<List<T>> typeReference) throws Exception {
        return objectMapper.copy()
                .registerModule(new JavaTimeModule())
                .readValue(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                typeReference
        );
    }

    protected String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    protected long countRows(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    protected LocalDate previousWorkingDay(LocalDate date) {
        LocalDate candidate = date.minusDays(1);
        while (isWeekend(candidate)) {
            candidate = candidate.minusDays(1);
        }
        return candidate;
    }

    protected LocalDate nextWorkingDayOnOrAfter(LocalDate date) {
        LocalDate candidate = date;
        while (isWeekend(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    protected LocalDate subtractWorkingDays(LocalDate date, int workingDays) {
        LocalDate candidate = date;
        int removed = 0;

        while (removed < workingDays) {
            candidate = candidate.minusDays(1);
            if (!isWeekend(candidate)) {
                removed++;
            }
        }

        return candidate;
    }

    protected LocalDate addWorkingDays(LocalDate date, int workingDays) {
        LocalDate candidate = date;
        int added = 0;

        while (added < workingDays) {
            candidate = candidate.plusDays(1);
            if (!isWeekend(candidate)) {
                added++;
            }
        }

        return candidate;
    }

    protected AuthResponse registerUser(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "firstName", "Demo",
                                        "lastName", "Candidate",
                                        "email", email,
                                        "password", password,
                                        "confirmPassword", password
                                )))
                )
                .andReturn();

        return read(result, AuthResponse.class);
    }

    protected AuthResponse loginUser(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of(
                                        "email", email,
                                        "password", password
                                )))
                )
                .andReturn();

        return read(result, AuthResponse.class);
    }

    private boolean isWeekend(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }
}
