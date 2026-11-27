package lab5.photo.exception;

/**
 * Базове контрольоване (checked) виключення для помилок валідації фотографій.
 * Успадковує java.lang.Exception, тому компілятор змушує обробляти або прокидати його.
 */
public class PhotoValidationException extends Exception {
    private static final long serialVersionUID = 1L;

    public PhotoValidationException(String message) {
        super(message);
    }

    public PhotoValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
