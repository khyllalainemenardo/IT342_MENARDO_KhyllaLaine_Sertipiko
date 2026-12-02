package edu.cit.sertipiko.entity;

import jakarta.persistence.Basic;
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

@Entity
@Table(name = "certificate_templates")
public class CertificateTemplate {

    public static final String DEFAULT_COLOR = "#1F1D1B";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "template_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seminar_id", nullable = false, unique = true)
    private Seminar seminar;

    @Basic(fetch = FetchType.LAZY)
    @Column(name = "image_data", nullable = false, length = 6_000_000)
    private byte[] imageData;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(name = "image_width", nullable = false)
    private int imageWidth;

    @Column(name = "image_height", nullable = false)
    private int imageHeight;

    @Column(name = "name_x", nullable = false)
    private int nameX;

    @Column(name = "name_y", nullable = false)
    private int nameY;

    @Column(name = "font_size", nullable = false)
    private int fontSize;

    @Column(name = "text_color", nullable = false, length = 7)
    private String textColor;

    @Column(name = "show_details", nullable = false)
    private boolean showDetails;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    protected CertificateTemplate() {
    }

    public CertificateTemplate(Seminar seminar) {
        this.seminar = seminar;
        this.textColor = DEFAULT_COLOR;
        this.showDetails = true;
    }

    /** Stores a new image and resets the name position to a sensible default for its size. */
    public void replaceImage(byte[] data, String contentType, int width, int height, Instant now) {
        this.imageData = data;
        this.contentType = contentType;
        this.imageWidth = width;
        this.imageHeight = height;
        this.uploadedAt = now;
        this.nameX = width / 2;
        this.nameY = Math.round(height * 0.48f);
        this.fontSize = Math.max(12, Math.round(height * 0.065f));
    }

    public void updateLayout(int nameX, int nameY, int fontSize, String textColor, boolean showDetails) {
        this.nameX = nameX;
        this.nameY = nameY;
        this.fontSize = fontSize;
        this.textColor = textColor;
        this.showDetails = showDetails;
    }

    public Long getId() {
        return id;
    }

    public Seminar getSeminar() {
        return seminar;
    }

    public byte[] getImageData() {
        return imageData;
    }

    public String getContentType() {
        return contentType;
    }

    public int getImageWidth() {
        return imageWidth;
    }

    public int getImageHeight() {
        return imageHeight;
    }

    public int getNameX() {
        return nameX;
    }

    public int getNameY() {
        return nameY;
    }

    public int getFontSize() {
        return fontSize;
    }

    public String getTextColor() {
        return textColor;
    }

    public boolean isShowDetails() {
        return showDetails;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
