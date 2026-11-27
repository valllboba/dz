package lab5.photo.exception;

/**
 * Обов'язкове контрольоване (checked) виключення варіанта 25:
 * генерується, коли у фотографії відсутні або некоректні обов'язкові EXIF-метадані.
 */
public class MetadataMissingException extends PhotoValidationException {
    private static final long serialVersionUID = 1L;

    private final String missingTag; // Назва відсутнього або пошкодженого EXIF-тегу

    public MetadataMissingException(String message, String missingTag) {
        super(message);
        this.missingTag = missingTag;
    }

    public MetadataMissingException(String message, String missingTag, Throwable cause) {
        super(message, cause);
        this.missingTag = missingTag;
    }

    public String getMissingTag() {
        return missingTag;
    }
}
