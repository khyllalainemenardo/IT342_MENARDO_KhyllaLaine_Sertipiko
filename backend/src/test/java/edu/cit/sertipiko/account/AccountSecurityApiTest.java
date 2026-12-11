package edu.cit.sertipiko.account;

import edu.cit.sertipiko.ApiTestBase;
import edu.cit.sertipiko.entity.Role;
import edu.cit.sertipiko.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Standard features (account): registration, login lockout, DTO responses, CORS. */
class AccountSecurityApiTest extends ApiTestBase {

    @Test
    void register_valid_returns201WithoutPasswordHash() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Juan Dela Cruz","email":"Juan.DelaCruz@cit.edu","department":"CCS",
                         "password":"Password123","confirmPassword":"Password123"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("juan.delacruz@cit.edu"))
                .andExpect(jsonPath("$.role").value("PARTICIPANT"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("$2a$"))));

        User saved = users.findByEmail("juan.delacruz@cit.edu").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2a$12$"); // BCrypt, cost 12
    }

    @Test
    void register_invalidEmailAndWeakPassword_returns400() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Juan","email":"not-an-email","department":"CCS",
                         "password":"short","confirmPassword":"short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Enter a valid email address."))
                .andExpect(jsonPath("$.errors.password").exists());
        assertThat(users.count()).isZero();
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        user("Juan Dela Cruz", Role.PARTICIPANT);
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"fullName":"Juan Dela Cruz","email":"juan.dela.cruz@cit.edu","department":"CCS",
                         "password":"Password123","confirmPassword":"Password123"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").value("An account with this email already exists."));
    }

    @Test
    void login_fiveWrongPasswords_locksAccountAndLockIsStoredInDatabase() throws Exception {
        user("Paolo Participant", Role.PARTICIPANT, "Password123");
        String wrong = "{\"email\":\"paolo.participant@cit.edu\",\"password\":\"Wrong12345\"}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password."));
        }
        // Even the right password is refused while locked.
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"paolo.participant@cit.edu\",\"password\":\"Password123\"}"))
                .andExpect(status().isTooManyRequests());

        // ISS-02: the lock lives in the database, so a restart does not clear it.
        assertThat(counters.findById("login:paolo.participant@cit.edu"))
                .hasValueSatisfying(c -> assertThat(c.getLockedUntil()).isNotNull());
    }

    @Test
    void me_returnsOwnProfileWithoutInternalFields() throws Exception {
        User u = user("Paolo Participant", Role.PARTICIPANT);
        mvc.perform(get("/api/auth/me").with(as(u)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("paolo.participant@cit.edu"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.passwordChangedAt").doesNotExist());
    }

    @Test
    void unknownApiPath_returns404Json() throws Exception {
        User u = user("Paolo Participant", Role.PARTICIPANT);
        mvc.perform(get("/api/does-not-exist").with(as(u)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void cors_allowsFrontendOriginOnly() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void stateChangingRequest_withoutCsrfToken_returns403() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        mvc.perform(post("/api/organizer/seminars").with(as(organizer))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Your security token has expired. Refresh the page and try again."));
    }
}
