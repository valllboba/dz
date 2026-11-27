package lab5.photo.exception;

/**
 * Неконтрольоване (unchecked) виключення для критичних збоїв читання потоку фото
 * (наприклад, null-посилання або порожній файл розміром 0 байт).
 */
public class CorruptedPhotoStreamException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public CorruptedPhotoStreamException(String message) {
        super(message);
    }
}
