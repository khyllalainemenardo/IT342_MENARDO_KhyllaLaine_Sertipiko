package edu.cit.sertipiko.service;

import edu.cit.sertipiko.client.GoogleDriveClient;
import edu.cit.sertipiko.config.AppProperties;
import edu.cit.sertipiko.dto.DriveStatusResponse;
import edu.cit.sertipiko.entity.DriveAccount;
import edu.cit.sertipiko.exception.ApiException;
import edu.cit.sertipiko.repository.DriveAccountRepository;
import edu.cit.sertipiko.repository.SeminarRepository;
import edu.cit.sertipiko.repository.UserRepository;
import edu.cit.sertipiko.security.TokenCipher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Organizer's Google Drive connection and certificate uploads (FR-37). */
@Service
public class DriveService {

    private final GoogleDriveClient drive;
    private final DriveAccountRepository accounts;
    private final SeminarRepository seminars;
    private final UserRepository users;
    private final TokenCipher cipher;
    private final TransactionTemplate tx;
    private final AppProperties props;

    public DriveService(GoogleDriveClient drive, DriveAccountRepository accounts, SeminarRepository seminars,
                        UserRepository users, TokenCipher cipher, TransactionTemplate tx,
                        AppProperties props) {
        this.drive = drive;
        this.accounts = accounts;
        this.seminars = seminars;
        this.users = users;
        this.cipher = cipher;
        this.tx = tx;
        this.props = props;
    }

    public DriveStatusResponse status(Long userId) {
        Optional<DriveAccount> acc = accounts.findByUser_Id(userId);
        return new DriveStatusResponse(drive.isConfigured(), acc.isPresent(),
                acc.map(DriveAccount::getConnectedAt).orElse(null), props.mailConfigured());
    }

    /** Returns the Google consent URL; the state value is kept in the session to stop CSRF on the callback. */
    public String[] startConnect() {
        if (!drive.isConfigured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Google Drive is not configured on the server.");
        }
        String state = UUID.randomUUID().toString();
        return new String[]{state, drive.authorizationUrl(state)};
    }

    public void finishConnect(Long userId, String code) {
        String enc = cipher.encrypt(drive.exchangeCode(code));
        tx.executeWithoutResult(s -> {
            DriveAccount acc = accounts.findByUser_Id(userId)
                    .orElseGet(() -> new DriveAccount(users.getReferenceById(userId)));
            acc.connect(enc, Instant.now());
            accounts.save(acc);
        });
    }

    public void disconnect(Long userId) {
        accounts.findByUser_Id(userId).ifPresent(acc -> {
            drive.revoke(cipher.decrypt(acc.getRefreshTokenEnc()));
            tx.executeWithoutResult(s -> accounts.deleteById(acc.getId()));
        });
    }

    /** Uploads into the seminar's folder; returns null when the organizer has not connected Drive. */
    public String upload(Long organizerId, Long seminarId, String seminarTitle, String fileName, byte[] pdf) {
        Optional<DriveAccount> acc = accounts.findByUser_Id(organizerId);
        if (acc.isEmpty() || !drive.isConfigured()) {
            return null;
        }
        String token = drive.accessToken(cipher.decrypt(acc.get().getRefreshTokenEnc()));
        String folder = folder(token, seminarId, seminarTitle, false);
        try {
            return drive.uploadPdf(token, folder, fileName, pdf);
        } catch (GoogleDriveClient.FolderMissingException e) {
            return drive.uploadPdf(token, folder(token, seminarId, seminarTitle, true), fileName, pdf);
        }
    }

    private synchronized String folder(String token, Long seminarId, String title, boolean recreate) {
        String existing = seminars.findById(seminarId).map(s -> s.getDriveFolderId()).orElse(null);
        if (existing != null && !recreate) {
            return existing;
        }
        String id = drive.createFolder(token, "Sertipiko - " + title);
        tx.executeWithoutResult(s -> seminars.findById(seminarId).ifPresent(sem -> sem.setDriveFolderId(id)));
        return id;
    }
}
