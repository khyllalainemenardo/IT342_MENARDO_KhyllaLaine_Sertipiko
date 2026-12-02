package edu.cit.sertipiko.client;

/** A call to Brevo, Google Drive, or reCAPTCHA failed. The message is safe to store and show to organizers. */
public class ExternalServiceException extends RuntimeException {

    public ExternalServiceException(String message) {
        super(message);
    }

    public ExternalServiceException(String message, Throwable cause) {
        super(message, cause);
    }
}
