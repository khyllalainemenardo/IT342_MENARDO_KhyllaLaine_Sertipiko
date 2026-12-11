package edu.cit.sertipiko.core;

import edu.cit.sertipiko.ApiTestBase;
import edu.cit.sertipiko.entity.Registration;
import edu.cit.sertipiko.entity.Role;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Core feature: seminar creation, access control, and registration rules. */
class SeminarApiTest extends ApiTestBase {

    private static String seminarJson(String title, Instant start, Instant end, int capacity) {
        return """
                {"title":"%s","description":"How to spot phishing.","venue":"AVR",
                 "startTime":"%s","endTime":"%s","capacity":%d}
                """.formatted(title, start, end, capacity);
    }

    private static Instant tomorrow() {
        return Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
    }

    @Test
    void createSeminar_validRequest_returns201AndPending() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);

        mvc.perform(post("/api/organizer/seminars").with(as(organizer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seminarJson("Data Privacy Workshop", tomorrow(), tomorrow().plusSeconds(7200), 40)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Data Privacy Workshop"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.seatsLeft").value(40));

        assertThat(seminars.count()).isEqualTo(1);
    }

    @Test
    void createSeminar_blankTitleAndZeroCapacity_returns400WithFieldErrors() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);

        mvc.perform(post("/api/organizer/seminars").with(as(organizer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seminarJson("", tomorrow(), tomorrow().plusSeconds(3600), 0)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.title").value("Title is required."))
                .andExpect(jsonPath("$.errors.capacity").value("Capacity must be at least 1."))
                .andExpect(content().string(not(containsString("Exception"))));

        assertThat(seminars.count()).isZero();
    }

    @Test
    void createSeminar_endBeforeStart_returns400BusinessRule() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);

        mvc.perform(post("/api/organizer/seminars").with(as(organizer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seminarJson("Workshop", tomorrow(), tomorrow().minusSeconds(3600), 10)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.endTime").value("End time must be after the start time."));
    }

    @Test
    void createSeminar_malformedJson_returns400WithoutDetails() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);

        mvc.perform(post("/api/organizer/seminars").with(as(organizer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"capacity\": \"lots\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request body is invalid."))
                .andExpect(content().string(not(containsString("Jackson"))));
    }

    @Test
    void listSeminars_unauthenticated_returns401Json() throws Exception {
        mvc.perform(get("/api/organizer/seminars"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("You need to sign in to access this resource."));
    }

    @Test
    void participant_callingOrganizerEndpoint_returns403() throws Exception {
        User participant = user("Paolo Participant", Role.PARTICIPANT);

        mvc.perform(post("/api/organizer/seminars").with(as(participant)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seminarJson("Sneaky", tomorrow(), tomorrow().plusSeconds(3600), 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        assertThat(seminars.count()).isZero();
    }

    @Test
    void organizer_editingAnotherOrganizersSeminar_returns403AndNothingChanges() throws Exception {
        User owner = user("Olivia Organizer", Role.ORGANIZER);
        User other = user("Oscar Other", Role.ORGANIZER);
        Seminar s = seminar(owner, SeminarStatus.PENDING, tomorrow(), Duration.ofHours(2), 30);

        mvc.perform(put("/api/organizer/seminars/" + s.getId()).with(as(other)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seminarJson("Hijacked", tomorrow(), tomorrow().plusSeconds(3600), 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You can only manage your own seminars."));
        mvc.perform(get("/api/organizer/seminars/" + s.getId() + "/attendance").with(as(other)))
                .andExpect(status().isForbidden());

        assertThat(seminars.findById(s.getId()).orElseThrow().getTitle()).isEqualTo("Cybersecurity Awareness Seminar");
    }

    @Test
    void organizer_unknownSeminarId_returns404() throws Exception {
        User owner = user("Olivia Organizer", Role.ORGANIZER);

        mvc.perform(get("/api/organizer/seminars/999999").with(as(owner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Seminar not found."));
    }

    @Test
    void register_twice_returns409AndKeepsOneRegistration() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User participant = user("Paolo Participant", Role.PARTICIPANT);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, tomorrow(), Duration.ofHours(2), 30);

        mvc.perform(post("/api/participant/seminars/" + s.getId() + "/register").with(as(participant)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myRegistrationStatus").value("REGISTERED"));
        mvc.perform(post("/api/participant/seminars/" + s.getId() + "/register").with(as(participant)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You are already registered for this seminar."));

        assertThat(registrations.count()).isEqualTo(1);
    }

    @Test
    void register_fullSeminar_returns409() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User first = user("Paolo Participant", Role.PARTICIPANT);
        User second = user("Pia Participant", Role.PARTICIPANT);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, tomorrow(), Duration.ofHours(2), 1);
        registrations.save(new Registration(s, first, Instant.now()));

        mvc.perform(post("/api/participant/seminars/" + s.getId() + "/register").with(as(second)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This seminar is full."));
    }

    @Test
    void participant_cancellingSomeoneElsesRegistration_isNotPossible() throws Exception {
        User organizer = user("Olivia Organizer", Role.ORGANIZER);
        User owner = user("Paolo Participant", Role.PARTICIPANT);
        User intruder = user("Ivan Intruder", Role.PARTICIPANT);
        Seminar s = seminar(organizer, SeminarStatus.APPROVED, tomorrow(), Duration.ofHours(2), 10);
        registrations.save(new Registration(s, owner, Instant.now()));

        // The registration is looked up by the signed-in user, never by an ID from the request.
        mvc.perform(delete("/api/participant/seminars/" + s.getId() + "/register").with(as(intruder)).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(registrations.findAll()).singleElement().matches(Registration::isActive);
    }

    @Test
    void adminList_pageSizeTooLarge_returns400() throws Exception {
        User admin = user("Ada Admin", Role.ADMIN);

        mvc.perform(get("/api/admin/seminars").param("size", "500").with(as(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").value("Size must be 1 to 100."));
        mvc.perform(get("/api/admin/seminars").param("size", "5").with(as(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.content").isArray());
    }
}
