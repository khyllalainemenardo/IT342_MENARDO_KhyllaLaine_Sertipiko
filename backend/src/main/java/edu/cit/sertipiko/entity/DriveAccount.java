package edu.cit.sertipiko.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/** An organizer's Google Drive connection (FR-35). The refresh token is stored encrypted. */
@Entity
@Table(name = "drive_accounts")
public class DriveAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "drive_account_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "refresh_token_enc", nullable = false, length = 1024)
    private String refreshTokenEnc;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt;

    protected DriveAccount() {
    }

    public DriveAccount(User user) {
        this.user = user;
    }

    public void connect(String refreshTokenEnc, Instant now) {
        this.refreshTokenEnc = refreshTokenEnc;
        this.connectedAt = now;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getRefreshTokenEnc() {
        return refreshTokenEnc;
    }

    public Instant getConnectedAt() {
        return connectedAt;
    }
}
