package edu.cit.sertipiko;

import edu.cit.sertipiko.entity.Role;
import edu.cit.sertipiko.entity.Seminar;
import edu.cit.sertipiko.entity.SeminarStatus;
import edu.cit.sertipiko.entity.User;
import edu.cit.sertipiko.entity.UserStatus;
import edu.cit.sertipiko.repository.AttendanceRepository;
import edu.cit.sertipiko.repository.CertificateRepository;
import edu.cit.sertipiko.repository.CertificateTemplateRepository;
import edu.cit.sertipiko.repository.DriveAccountRepository;
import edu.cit.sertipiko.repository.PasswordResetTokenRepository;
import edu.cit.sertipiko.repository.RateLimitCounterRepository;
import edu.cit.sertipiko.repository.RegistrationRepository;
import edu.cit.sertipiko.repository.SeminarRepository;
import edu.cit.sertipiko.repository.UserRepository;
import edu.cit.sertipiko.security.AppUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

/** Spring Boot + MockMvc against an in-memory database that is emptied before every test. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiTestBase {

    @Autowired protected MockMvc mvc;
    @Autowired protected UserRepository users;
    @Autowired protected SeminarRepository seminars;
    @Autowired protected RegistrationRepository registrations;
    @Autowired protected AttendanceRepository attendance;
    @Autowired protected CertificateRepository certificates;
    @Autowired protected CertificateTemplateRepository templates;
    @Autowired protected DriveAccountRepository driveAccounts;
    @Autowired protected PasswordResetTokenRepository resetTokens;
    @Autowired protected RateLimitCounterRepository counters;
    @Autowired protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanDatabase() {
        certificates.deleteAll();
        attendance.deleteAll();
        templates.deleteAll();
        registrations.deleteAll();
        seminars.deleteAll();
        driveAccounts.deleteAll();
        resetTokens.deleteAll();
        counters.deleteAll();
        users.deleteAll();
    }

    protected User user(String name, Role role) {
        return user(name, role, "Password123");
    }

    protected User user(String name, Role role, String password) {
        User u = new User();
        u.setEmail(name.toLowerCase().replace(' ', '.') + "@cit.edu");
        u.setFullName(name);
        u.setDepartment("College of Computer Studies");
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setQrToken(UUID.randomUUID().toString().replace("-", ""));
        return users.save(u);
    }

    /** Signs the request in as {@code u}, the same way the session login does. */
    protected static RequestPostProcessor as(User u) {
        AppUserDetails principal = AppUserDetails.from(u, Instant.now());
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
    }

    /** A seminar saved directly (bypassing the "must start in the future" rule) for setting up scenarios. */
    protected Seminar seminar(User organizer, SeminarStatus status, Instant start, Duration length, int capacity) {
        Seminar s = new Seminar();
        s.setOrganizer(organizer);
        s.setTitle("Cybersecurity Awareness Seminar");
        s.setDescription("How to spot phishing.");
        s.setVenue("CIT-U Audio Visual Room");
        s.setStartTime(start);
        s.setEndTime(start.plus(length));
        s.setCapacity(capacity);
        s.setStatus(status);
        return seminars.save(s);
    }
}
