package edu.cit.sertipiko.integration;

import edu.cit.sertipiko.client.BrevoEmailClient;
import edu.cit.sertipiko.client.ExternalServiceException;
import edu.cit.sertipiko.client.GoogleDriveClient;
import edu.cit.sertipiko.client.RecaptchaClient;
import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;

/** External systems (Brevo email, Google Drive, reCAPTCHA) failing or being slow. */
@SpringBootTest
class ExternalIntegrationResilienceTest {

    @Autowired
    RestClient.Builder springBuilder;

    private static AppProperties props() {
        return new AppProperties("cit.edu", "http://localhost:5173", "Asia/Manila", null, null, null,
                new AppProperties.Mail("test-key", "noreply@cit.edu", "Sertipiko"), null,
                new AppProperties.Google("client-id", "client-secret", null, null),
                new AppProperties.Recaptcha("site-key", "secret"));
    }

    @Test
    void outboundCalls_haveReadTimeout_slowServerFailsFast() throws Exception {
        // A server that accepts the connection but never answers.
        try (ServerSocket server = new ServerSocket(0)) {
            Thread accept = new Thread(() -> {
                try (Socket ignored = server.accept()) {
                    Thread.sleep(10_000);
                } catch (Exception ignored) {
                    // closed by the test
                }
            });
            accept.setDaemon(true);
            accept.start();

            RestClient client = springBuilder.clone().build();
            long started = System.nanoTime();
            assertThatThrownBy(() -> client.get().uri("http://127.0.0.1:" + server.getLocalPort() + "/slow")
                    .retrieve().toBodilessEntity())
                    .isInstanceOf(ResourceAccessException.class);
            long seconds = (System.nanoTime() - started) / 1_000_000_000;
            assertThat(seconds).isLessThan(5); // test read timeout is 1s
        }
    }

    @Test
    void brevo_timeout_becomesExternalServiceExceptionWithFriendlyMessage() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        BrevoEmailClient brevo = new BrevoEmailClient(props(), builder);

        assertThatThrownBy(() -> brevo.send("a@cit.edu", "A", "Subject", "<p>x</p>", "x", List.of()))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("did not respond in time");
    }

    @Test
    void brevo_serverError_becomesExternalServiceException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email")).andRespond(withServerError());
        BrevoEmailClient brevo = new BrevoEmailClient(props(), builder);

        assertThatThrownBy(() -> brevo.send("a@cit.edu", "A", "Subject", "<p>x</p>", "x", null))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("HTTP 500");
    }

    @Test
    void googleDrive_timeoutDuringUpload_becomesExternalServiceException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        GoogleDriveClient drive = new GoogleDriveClient(props(), new com.fasterxml.jackson.databind.ObjectMapper(), builder);

        // Before hardening this escaped as ResourceAccessException and left the certificate PENDING.
        assertThatThrownBy(() -> drive.uploadPdf("token", "folder", "c.pdf", new byte[]{1, 2, 3}))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("did not respond in time");
    }

    @Test
    void recaptcha_unreachable_returns503InsteadOf500() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://www.google.com/recaptcha/api/siteverify"))
                .andRespond(withException(new SocketTimeoutException("connect timed out")));
        RecaptchaClient recaptcha = new RecaptchaClient(props(), builder);

        assertThatThrownBy(() -> recaptcha.verify("token", "127.0.0.1"))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
