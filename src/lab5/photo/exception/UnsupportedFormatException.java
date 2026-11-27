package lab5.photo.exception;

/**
 * Обов'язкове контрольоване (checked) виключення варіанта 25:
 * генерується, коли файл має непідтримуваний формат (не JPG/PNG).
 */
public class UnsupportedFormatException extends PhotoValidationException {
    private static final long serialVersionUID = 1L;

    private final String actualFormat; // Фактичне розширення файлу

    public UnsupportedFormatException(String message, String actualFormat) {
        super(message);
        this.actualFormat = actualFormat;
    }

    /**
     * Конструктор для побудови ланцюжка виключень (Exception Chaining) із збереженням причини.
     */
    public UnsupportedFormatException(String message, String actualFormat, Throwable cause) {
        super(message, cause);
        this.actualFormat = actualFormat;
    }

    public String getActualFormat() {
        return actualFormat;
    }
}
