package edu.cit.sertipiko.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.cit.sertipiko.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClientException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Google Drive REST API v3 with OAuth 2.0. Uses only the drive.file scope, so Sertipiko can see
 * and manage only the folders and files it created (NFR Security).
 */
@Component
public class GoogleDriveClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleDriveClient.class);

    public static final String SCOPE = "https://www.googleapis.com/auth/drive.file";
    private static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    private static final String FILES_URL = "https://www.googleapis.com/drive/v3/files";
    private static final String UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files";

    /** Raised when the parent folder no longer exists (for example, the organizer deleted it). */
    public static class FolderMissingException extends ExternalServiceException {
        public FolderMissingException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private record CachedToken(String value, Instant expiresAt) {
    }

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Map<String, CachedToken> accessTokens = new ConcurrentHashMap<>();

    public GoogleDriveClient(AppProperties appProperties, ObjectMapper objectMapper, RestClient.Builder builder) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.restClient = builder.clone().build();
    }

    public boolean isConfigured() {
        return appProperties.googleConfigured();
    }

    public String authorizationUrl(String state) {
        return UriComponentsBuilder.fromUriString(AUTH_URL)
                .queryParam("client_id", appProperties.google().clientId())
                .queryParam("redirect_uri", appProperties.googleRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", SCOPE)
                .queryParam("access_type", "offline")
                .queryParam("prompt", "consent")
                .queryParam("include_granted_scopes", "false")
                .queryParam("state", state)
                .encode()
                .build()
                .toUriString();
    }

    /** Exchanges the authorization code for a refresh token. */
    public String exchangeCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", appProperties.google().clientId());
        form.add("client_secret", appProperties.google().clientSecret());
        form.add("redirect_uri", appProperties.googleRedirectUri());
        form.add("grant_type", "authorization_code");
        Map<?, ?> res = postForm(TOKEN_URL, form);
        Object refresh = res.get("refresh_token");
        if (!(refresh instanceof String s) || s.isBlank()) {
            throw new ExternalServiceException("Google did not return a refresh token. Remove Sertipiko from your "
                    + "Google account's third-party access and connect again.");
        }
        Object access = res.get("access_token");
        if (access instanceof String a) {
            cache(s, a, res.get("expires_in"));
        }
        return s;
    }

    public String accessToken(String refreshToken) {
        CachedToken cached = accessTokens.get(refreshToken);
        if (cached != null && Instant.now().isBefore(cached.expiresAt())) {
            return cached.value();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", appProperties.google().clientId());
        form.add("client_secret", appProperties.google().clientSecret());
        form.add("refresh_token", refreshToken);
        form.add("grant_type", "refresh_token");
        Map<?, ?> res = postForm(TOKEN_URL, form);
        if (!(res.get("access_token") instanceof String access)) {
            throw new ExternalServiceException("Google did not return an access token. Reconnect Google Drive.");
        }
        cache(refreshToken, access, res.get("expires_in"));
        return access;
    }

    public String createFolder(String accessToken, String name) {
        Map<String, Object> metadata = Map.of(
                "name", name,
                "mimeType", "application/vnd.google-apps.folder");
        try {
            Map<?, ?> res = restClient.post()
                    .uri(FILES_URL + "?fields=id")
                    .headers(h -> h.setBearerAuth(accessToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(metadata)
                    .retrieve()
                    .body(Map.class);
            return requireId(res);
        } catch (RestClientResponseException ex) {
            throw driveError("create the Drive folder", ex);
        } catch (RestClientException ex) {
            throw unreachable("create the Drive folder", ex);
        }
    }

    public String uploadPdf(String accessToken, String folderId, String fileName, byte[] pdf) {
        String boundary = "sertipiko-" + UUID.randomUUID();
        byte[] body;
        try {
            String metadata = objectMapper.writeValueAsString(Map.of(
                    "name", fileName,
                    "mimeType", "application/pdf",
                    "parents", List.of(folderId)));
            ByteArrayOutputStream out = new ByteArrayOutputStream(pdf.length + 512);
            out.writeBytes(("--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"
                    + metadata + "\r\n--" + boundary + "\r\nContent-Type: application/pdf\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.writeBytes(pdf);
            out.writeBytes(("\r\n--" + boundary + "--").getBytes(StandardCharsets.UTF_8));
            body = out.toByteArray();
        } catch (JsonProcessingException e) {
            throw new ExternalServiceException("Could not prepare the Drive upload.", e);
        }

        try {
            Map<?, ?> res = restClient.post()
                    .uri(UPLOAD_URL + "?uploadType=multipart&fields=id")
                    .headers(h -> h.setBearerAuth(accessToken))
                    .contentType(MediaType.parseMediaType("multipart/related; boundary=" + boundary))
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return requireId(res);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                throw new FolderMissingException("The seminar's Drive folder no longer exists.", ex);
            }
            throw driveError("upload the certificate to Drive", ex);
        } catch (RestClientException ex) {
            throw unreachable("upload the certificate to Drive", ex);
        }
    }

    /** Best effort: tells Google to drop the grant when the organizer disconnects. */
    public void revoke(String refreshToken) {
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("token", refreshToken);
            restClient.post().uri(REVOKE_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            // The local token is deleted either way.
            log.info("Google token revoke failed (ignored): {}", ex.toString());
        } finally {
            accessTokens.remove(refreshToken);
        }
    }

    private Map<?, ?> postForm(String url, MultiValueMap<String, String> form) {
        try {
            Map<?, ?> res = restClient.post().uri(url)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            if (res == null) {
                throw new ExternalServiceException("Google returned an empty response.");
            }
            return res;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 400 || ex.getStatusCode().value() == 401) {
                log.warn("Google token request refused (HTTP {})", ex.getStatusCode().value());
                throw new ExternalServiceException(
                        "Google Drive access was revoked or expired. Reconnect Google Drive and retry.", ex);
            }
            throw driveError("sign in to Google", ex);
        } catch (ExternalServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw unreachable("sign in to Google", ex);
        }
    }

    private void cache(String refreshToken, String accessToken, Object expiresIn) {
        long seconds = expiresIn instanceof Number n ? n.longValue() : 3600;
        accessTokens.put(refreshToken, new CachedToken(accessToken, Instant.now().plusSeconds(Math.max(60, seconds - 120))));
    }

    private static String requireId(Map<?, ?> res) {
        if (res != null && res.get("id") instanceof String id && !id.isBlank()) {
            return id;
        }
        throw new ExternalServiceException("Google Drive did not return a file ID.");
    }

    private static ExternalServiceException unreachable(String action, Exception ex) {
        log.warn("Google Drive unreachable while trying to {}: {}", action, ex.toString());
        return new ExternalServiceException("Google Drive did not respond in time while trying to " + action
                + ". Click Retry failed deliveries later.", ex);
    }

    private static ExternalServiceException driveError(String action, RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        log.warn("Google Drive error while trying to {} (HTTP {}): {}", action, status,
                ex.getResponseBodyAsString().length() > 200 ? ex.getResponseBodyAsString().substring(0, 200)
                        : ex.getResponseBodyAsString());
        String hint = switch (status) {
            case 401 -> " Reconnect Google Drive.";
            case 403 -> " Check the Drive storage quota and permissions.";
            default -> "";
        };
        return new ExternalServiceException("Could not " + action + " (HTTP " + status + ")." + hint, ex);
    }
}
