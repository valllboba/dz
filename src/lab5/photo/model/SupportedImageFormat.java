package lab5.photo.model;

/**
 * Перелік підтримуваних форматів зображень для зчитування EXIF-метаданих.
 */
public enum SupportedImageFormat {
    JPG,
    JPEG,
    PNG;

    /**
     * Визначає формат за розширенням у назві файлу.
     * Якщо розширення відсутнє або не входить до JPG/JPEG/PNG — кидає IllegalArgumentException.
     */
    public static SupportedImageFormat parseExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            throw new IllegalArgumentException("У файлу '" + fileName + "' відсутнє розширення.");
        }
        int dotIndex = fileName.lastIndexOf('.');
        String ext = fileName.substring(dotIndex + 1).trim().toUpperCase();
        if (ext.isEmpty()) {
            throw new IllegalArgumentException("Порожнє розширення у назві файлу '" + fileName + "'.");
        }
        // valueOf автоматично кине IllegalArgumentException, якщо формат не JPG/JPEG/PNG
        return SupportedImageFormat.valueOf(ext);
    }
}
