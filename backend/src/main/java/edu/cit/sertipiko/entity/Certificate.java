package edu.cit.sertipiko.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "certificates")
public class Certificate {

    private static final int ERROR_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "certificate_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false, unique = true)
    private Registration registration;

    @Column(name = "verification_code", nullable = false, unique = true, length = 16)
    private String verificationCode;

    @Column(name = "holder_name", nullable = false, length = 100)
    private String holderName;

    @Column(name = "seminar_title", nullable = false, length = 150)
    private String seminarTitle;

    @Column(name = "seminar_date", nullable = false)
    private Instant seminarDate;

    @Column(name = "issuing_department", length = 120)
    private String issuingDepartment;

    @Column(name = "drive_file_id", length = 128)
    private String driveFileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "drive_status", nullable = false, length = 20)
    private DriveStatus driveStatus;

    @Column(name = "drive_error", length = ERROR_MAX)
    private String driveError;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_status", nullable = false, length = 20)
    private EmailStatus emailStatus;

    @Column(name = "email_error", length = ERROR_MAX)
    private String emailError;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "emailed_at")
    private Instant emailedAt;

    protected Certificate() {
    }

    /**
     * Copies the holder name, seminar title, date, and issuing department at issue time,
     * so the certificate never changes after release (FR-32).
     */
    public Certificate(Registration registration, String verificationCode, Instant now) {
        Seminar seminar = registration.getSeminar();
        this.registration = registration;
        this.verificationCode = verificationCode;
        this.holderName = registration.getUser().getFullName();
        this.seminarTitle = seminar.getTitle();
        this.seminarDate = seminar.getStartTime();
        this.issuingDepartment = seminar.getOrganizer().getDepartment();
        this.driveStatus = DriveStatus.PENDING;
        this.emailStatus = EmailStatus.PENDING;
        this.issuedAt = now;
    }

    public void markUploaded(String fileId) {
        this.driveFileId = fileId;
        this.driveStatus = DriveStatus.UPLOADED;
        this.driveError = null;
    }

    public void markDrive(DriveStatus status, String error) {
        this.driveStatus = status;
        this.driveError = truncate(error);
    }

    public void markEmailSent(Instant at) {
        this.emailStatus = EmailStatus.SENT;
        this.emailedAt = at;
        this.emailError = null;
    }

    public void markEmailFailed(String error) {
        this.emailStatus = EmailStatus.FAILED;
        this.emailError = truncate(error);
    }

    /** Puts failed steps back to PENDING so the delivery job tries them again. */
    public boolean resetFailedForRetry() {
        boolean changed = false;
        if (emailStatus == EmailStatus.FAILED) {
            emailStatus = EmailStatus.PENDING;
            changed = true;
        }
        if (driveStatus == DriveStatus.FAILED || driveStatus == DriveStatus.NOT_CONNECTED) {
            driveStatus = DriveStatus.PENDING;
            changed = true;
        }
        return changed;
    }

    /** Puts an upload that was skipped (Drive not connected) back in the queue. */
    public boolean requeueDriveUpload() {
        if (driveStatus != DriveStatus.NOT_CONNECTED && driveStatus != DriveStatus.FAILED) {
            return false;
        }
        driveStatus = DriveStatus.PENDING;
        driveError = null;
        return true;
    }

    private static String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() <= ERROR_MAX ? s : s.substring(0, ERROR_MAX);
    }

    public Long getId() {
        return id;
    }

    public Registration getRegistration() {
        return registration;
    }

    public String getVerificationCode() {
        return verificationCode;
    }

    public String getHolderName() {
        return holderName;
    }

    public String getSeminarTitle() {
        return seminarTitle;
    }

    public Instant getSeminarDate() {
        return seminarDate;
    }

    public String getIssuingDepartment() {
        return issuingDepartment;
    }

    public String getDriveFileId() {
        return driveFileId;
    }

    public DriveStatus getDriveStatus() {
        return driveStatus;
    }

    public String getDriveError() {
        return driveError;
    }

    public EmailStatus getEmailStatus() {
        return emailStatus;
    }

    public String getEmailError() {
        return emailError;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getEmailedAt() {
        return emailedAt;
    }
}
