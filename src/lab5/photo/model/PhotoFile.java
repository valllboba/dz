package lab5.photo.model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Модель реального фотофайлу на диску, що надходить на перевірку валідатора.
 */
public class PhotoFile {
    private final Path filePath;

    public PhotoFile(Path filePath) {
        if (filePath == null) {
            throw new IllegalArgumentException("Шлях до файлу не може бути null.");
        }
        this.filePath = filePath;
    }

    public Path getFilePath() {
        return filePath;
    }

    public String getFileName() {
        Path name = filePath.getFileName();
        return name != null ? name.toString() : filePath.toString();
    }

    /**
     * Повертає реальний розмір файлу на диску в байтах або -1, якщо файл не існує.
     */
    public long getFileSizeBytes() {
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            return -1L;
        }
        try {
            return Files.size(filePath);
        } catch (IOException e) {
            return -1L;
        }
    }

    @Override
    public String toString() {
        long size = getFileSizeBytes();
        String sizeText = size >= 0 ? size + " bytes" : "файл не знайдено";
        return String.format("PhotoFile{name='%s', size=%s}", getFileName(), sizeText);
    }
}
