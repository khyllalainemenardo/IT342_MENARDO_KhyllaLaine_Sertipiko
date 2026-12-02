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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "attendance")
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attendance_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registration_id", nullable = false, unique = true)
    private Registration registration;

    @Column(name = "check_in_at", nullable = false)
    private Instant checkInAt;

    @Column(name = "check_out_at")
    private Instant checkOutAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "check_in_scanned_by", nullable = false)
    private User checkInScannedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "check_out_scanned_by")
    private User checkOutScannedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "completion_status", nullable = false, length = 20)
    private CompletionStatus completionStatus;

    protected Attendance() {
    }

    public Attendance(Registration registration, Instant checkInAt, User scannedBy) {
        this.registration = registration;
        this.checkInAt = checkInAt;
        this.checkInScannedBy = scannedBy;
        this.completionStatus = CompletionStatus.INCOMPLETE;
    }

    public void recordCheckOut(Instant at, User scannedBy) {
        this.checkOutAt = at;
        this.checkOutScannedBy = scannedBy;
    }

    /** FR-24/FR-25: COMPLETED only when both scans exist and both fall within the event time. */
    public void evaluateCompletion(Seminar seminar) {
        boolean complete = checkInAt != null && checkOutAt != null
                && seminar.isWithinEventTime(checkInAt)
                && seminar.isWithinEventTime(checkOutAt)
                && !checkOutAt.isBefore(checkInAt);
        this.completionStatus = complete ? CompletionStatus.COMPLETED : CompletionStatus.INCOMPLETE;
    }

    public Long getId() {
        return id;
    }

    public Registration getRegistration() {
        return registration;
    }

    public Instant getCheckInAt() {
        return checkInAt;
    }

    public Instant getCheckOutAt() {
        return checkOutAt;
    }

    public CompletionStatus getCompletionStatus() {
        return completionStatus;
    }
}
