package lab5.photo.model;

/**
 * Результат успішного зчитування та валідації реальних EXIF-метаданих фотографії.
 */
public class ExifMetadata {
    private final SupportedImageFormat format;
    private final String cameraModel;
    private final String dateTimeOriginal;
    private final String resolution;
    private final String iso;
    private final int parsedTagsCount;

    public ExifMetadata(SupportedImageFormat format, String cameraModel,
                        String dateTimeOriginal, String resolution,
                        String iso, int parsedTagsCount) {
        this.format = format;
        this.cameraModel = cameraModel;
        this.dateTimeOriginal = dateTimeOriginal;
        this.resolution = resolution;
        this.iso = iso;
        this.parsedTagsCount = parsedTagsCount;
    }

    public SupportedImageFormat getFormat() {
        return format;
    }

    public String getCameraModel() {
        return cameraModel;
    }

    public String getDateTimeOriginal() {
        return dateTimeOriginal;
    }

    public String getResolution() {
        return resolution;
    }

    public String getIso() {
        return iso;
    }

    public int getParsedTagsCount() {
        return parsedTagsCount;
    }

    @Override
    public String toString() {
        return String.format(
                "EXIF [Формат: %s | Камера/Джерело: %s | Дата: %s | Роздільна здатність: %s | ISO: %s | Тегів зчитано: %d]",
                format, cameraModel, dateTimeOriginal, resolution, iso, parsedTagsCount
        );
    }
}
