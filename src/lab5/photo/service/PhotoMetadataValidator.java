package lab5.photo.service;

import lab5.photo.exception.CorruptedPhotoStreamException;
import lab5.photo.exception.MetadataMissingException;
import lab5.photo.exception.UnsupportedFormatException;
import lab5.photo.model.ExifMetadata;
import lab5.photo.model.PhotoFile;
import lab5.photo.model.SupportedImageFormat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Сервіс валідації метаданих реальних фотографій (Завдання 5.2.1, Варіант 25).
 * Читає справжні файли з диска, перевіряє формат JPG/PNG (з генерацією власного
 * виключення поверх системної помилки) та парсить бінарний блок EXIF через try-with-resources.
 */
public class PhotoMetadataValidator {

    /**
     * Визначає папку sample_photos незалежно від того, з якої робочої директорії запущено програму.
     */
    public Path resolveSamplePhotosDir() {
        List<Path> candidates = List.of(
                Path.of("sample_photos"),
                Path.of("lab5_variant25", "sample_photos")
        );
        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }

        // Резервний пошук відносно розташування скомпільованих класів (напр. out/ -> корінь проєкту)
        try {
            var codeSource = PhotoMetadataValidator.class.getProtectionDomain().getCodeSource();
            if (codeSource != null && codeSource.getLocation() != null) {
                Path codeLocation = Path.of(codeSource.getLocation().toURI());
                Path insideCodeDir = codeLocation.resolve("sample_photos");
                if (Files.isDirectory(insideCodeDir)) {
                    return insideCodeDir;
                }
                Path projectRoot = codeLocation.getParent();
                if (projectRoot != null && Files.isDirectory(projectRoot.resolve("sample_photos"))) {
                    return projectRoot.resolve("sample_photos");
                }
            }
        } catch (URISyntaxException | SecurityException ignored) {
            // Ігноруємо та повертаємо шлях за замовчуванням нижче
        }

        return Path.of("sample_photos");
    }

    /**
     * Перевіряє існування файлу, формат JPG/PNG та зчитує реальні EXIF-метадані з диска.
     */
    public ExifMetadata validateAndReadExif(PhotoFile photo)
            throws UnsupportedFormatException, MetadataMissingException {
        if (photo == null || photo.getFileSizeBytes() <= 0) {
            String name = (photo != null) ? photo.getFileName() : "null";
            throw new CorruptedPhotoStreamException(
                    "Критична помилка потоку: файл '" + name + "' не знайдено або він порожній (0 байт).");
        }

        // 1. Вимога варіанта 25: якщо формат не JPG/PNG — перехоплюємо та генеруємо власне виключення
        SupportedImageFormat format;
        try {
            format = SupportedImageFormat.parseExtension(photo.getFileName());
        } catch (IllegalArgumentException cause) {
            String rawExt = extractRawExtension(photo.getFileName());
            throw new UnsupportedFormatException(
                    "Формат файлу '" + photo.getFileName() + "' не підтримується. Дозволені лише JPG/PNG.",
                    rawExt,
                    cause
            );
        }

        // 2. Автоматичне закриття реального InputStream через try-with-resources
        try (ExifReader reader = new ExifReader(photo.getFilePath(), format)) {
            return reader.readMetadata();
        } catch (IOException e) {
            throw new CorruptedPhotoStreamException(
                    "Помилка закриття файлового потоку для '" + photo.getFileName() + "': " + e.getMessage());
        }
    }

    /**
     * Запускає пакетну перевірку 6 реальних тестових файлів із папки sample_photos/.
     */
    public void runBatchDemo() {
        Path samplesDir = resolveSamplePhotosDir();
        List<String> fileNames = List.of(
                "Canon_40D.jpg",
                "Nikon_D70.jpg",
                "exif_sample.png",
                "hopper.bmp",
                "no_exif.jpg",
                "broken_upload.jpg"
        );

        System.out.println("\n=== ДЕМОНСТРАЦІЯ ВАЛІДАТОРА РЕАЛЬНИХ ФОТОФАЙЛІВ (Варіант 25) ===");
        System.out.println("Папка з тестовими зображеннями: " + samplesDir.toAbsolutePath().normalize());

        for (int i = 0; i < fileNames.size(); i++) {
            PhotoFile photo = new PhotoFile(samplesDir.resolve(fileNames.get(i)));
            System.out.printf("%n[%d/%d] Перевірка файлу: %s%n", i + 1, fileNames.size(), photo);

            try {
                ExifMetadata metadata = validateAndReadExif(photo);
                System.out.println("   [OK] Валідація успішна: " + metadata);
            } catch (UnsupportedFormatException | MetadataMissingException e) {
                // Multi-catch для обох контрольованих (checked) виключень предметної області
                System.out.println("   [ПОМИЛКА CHECKED] " + e.getClass().getSimpleName() + ": " + e.getMessage());
                if (e instanceof UnsupportedFormatException unsupported) {
                    System.out.println("      -> Фактичний формат: " + unsupported.getActualFormat());
                } else if (e instanceof MetadataMissingException missing) {
                    System.out.println("      -> Відсутній блок/тег: " + missing.getMissingTag());
                }
                if (e.getCause() != null) {
                    System.out.println("      -> Першопричина (Exception Chaining): "
                            + e.getCause().getClass().getSimpleName() + " — " + e.getCause().getMessage());
                }
            } catch (CorruptedPhotoStreamException e) {
                // Перехоплення власного неконтрольованого (unchecked) виключення
                System.out.println("   [ПОМИЛКА UNCHECKED] " + e.getClass().getSimpleName() + ": " + e.getMessage());
            } finally {
                System.out.println("   [FINALLY] Завершено цикл перевірки файлу '" + photo.getFileName() + "'.");
            }
        }
    }

    private String extractRawExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "<без розширення>";
        }
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1).trim();
        return ext.isEmpty() ? "<порожнє>" : ext.toUpperCase();
    }
}
