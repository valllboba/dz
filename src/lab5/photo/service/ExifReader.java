package lab5.photo.service;

import lab5.photo.exception.CorruptedPhotoStreamException;
import lab5.photo.exception.MetadataMissingException;
import lab5.photo.model.ExifMetadata;
import lab5.photo.model.SupportedImageFormat;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Потоковий парсер бінарних EXIF-метаданих із реальних JPG та PNG файлів.
 * Реалізує AutoCloseable для гарантованого закриття InputStream у try-with-resources.
 */
public class ExifReader implements AutoCloseable {
    private static final byte[] PNG_SIGNATURE = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final int TAG_IMAGE_WIDTH = 0x0100;
    private static final int TAG_IMAGE_HEIGHT = 0x0101;
    private static final int TAG_MAKE = 0x010F;
    private static final int TAG_MODEL = 0x0110;
    private static final int TAG_ORIENTATION = 0x0112;
    private static final int TAG_SOFTWARE = 0x0131;
    private static final int TAG_DATE_TIME = 0x0132;
    private static final int TAG_EXIF_IFD_POINTER = 0x8769;
    private static final int TAG_ISO = 0x8827;
    private static final int TAG_DATE_TIME_ORIGINAL = 0x9003;
    private static final int TAG_DATE_TIME_DIGITIZED = 0x9004;
    private static final int TAG_EXIF_WIDTH = 0xA002;
    private static final int TAG_EXIF_HEIGHT = 0xA003;

    private final Path filePath;
    private final SupportedImageFormat format;
    private final InputStream inputStream;
    private boolean closed;

    public ExifReader(Path filePath, SupportedImageFormat format) {
        if (filePath == null || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new CorruptedPhotoStreamException("Файл фотографії не знайдено на диску: " + filePath);
        }
        try {
            if (Files.size(filePath) <= 0) {
                throw new CorruptedPhotoStreamException(
                        "Неможливо відкрити потік EXIF: файл '" + filePath.getFileName() + "' порожній (0 байт).");
            }
            this.filePath = filePath;
            this.format = format;
            this.inputStream = new BufferedInputStream(Files.newInputStream(filePath));
            this.closed = false;
        } catch (IOException e) {
            throw new CorruptedPhotoStreamException("Помилка відкриття файлового потоку: " + e.getMessage());
        }
    }

    /**
     * Зчитує бінарні заголовки зображення (JPEG APP1 або PNG eXIf/IHDR) та повертає EXIF-метадані.
     */
    public ExifMetadata readMetadata() throws MetadataMissingException {
        if (closed) {
            throw new IllegalStateException("Потік ExifReader вже закрито.");
        }

        try {
            ParsedContainer container = (format == SupportedImageFormat.PNG)
                    ? parsePngContainer()
                    : parseJpegContainer();

            if (container.tiffExifBytes == null || container.tiffExifBytes.length < 8) {
                throw new MetadataMissingException(
                        "У файлі '" + filePath.getFileName() + "' відсутній бінарний блок EXIF-метаданих.",
                        "EXIF (APP1 / eXIf)"
                );
            }

            Map<Integer, String> tags = parseTiffTags(container.tiffExifBytes);
            if (tags.isEmpty()) {
                throw new MetadataMissingException(
                        "Блок EXIF у файлі '" + filePath.getFileName() + "' не містить жодного розпізнаного тегу.",
                        "IFD0 Tags"
                );
            }

            String cameraModel = buildCameraOrSource(tags);
            String dateTime = firstNonBlank(
                    "Не вказано",
                    tags.get(TAG_DATE_TIME_ORIGINAL),
                    tags.get(TAG_DATE_TIME_DIGITIZED),
                    tags.get(TAG_DATE_TIME)
            );

            int width = container.width > 0
                    ? container.width
                    : parseIntOrZero(firstNonBlank(null, tags.get(TAG_EXIF_WIDTH), tags.get(TAG_IMAGE_WIDTH)));
            int height = container.height > 0
                    ? container.height
                    : parseIntOrZero(firstNonBlank(null, tags.get(TAG_EXIF_HEIGHT), tags.get(TAG_IMAGE_HEIGHT)));
            String resolution = (width > 0 && height > 0) ? (width + "x" + height) : "Невідомо";

            String iso = firstNonBlank("Н/Д", tags.get(TAG_ISO));

            return new ExifMetadata(format, cameraModel, dateTime, resolution, iso, tags.size());
        } catch (IOException e) {
            throw new CorruptedPhotoStreamException(
                    "Помилка читання байтів файлу '" + filePath.getFileName() + "': " + e.getMessage());
        }
    }

    private ParsedContainer parseJpegContainer() throws IOException {
        byte[] soi = inputStream.readNBytes(2);
        if (soi.length < 2 || (soi[0] & 0xFF) != 0xFF || (soi[1] & 0xFF) != 0xD8) {
            throw new CorruptedPhotoStreamException(
                    "Файл '" + filePath.getFileName() + "' пошкоджений або не має JPEG SOI-сигнатури (0xFFD8).");
        }

        byte[] exifBytes = null;
        int width = 0;
        int height = 0;

        while (true) {
            int markerPrefix = inputStream.read();
            if (markerPrefix == -1) {
                break;
            }
            if (markerPrefix != 0xFF) {
                continue;
            }

            int marker = inputStream.read();
            while (marker == 0xFF) {
                marker = inputStream.read();
            }
            if (marker == -1 || marker == 0xD9 || marker == 0xDA) { // EOI або SOS (початок стиснутих пікселів)
                break;
            }
            if (marker == 0x00 || marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
                continue;
            }

            byte[] lenBytes = inputStream.readNBytes(2);
            if (lenBytes.length < 2) {
                break;
            }
            int segmentLength = ((lenBytes[0] & 0xFF) << 8) | (lenBytes[1] & 0xFF);
            if (segmentLength < 2) {
                throw new CorruptedPhotoStreamException("Некоректна довжина сегмента JPEG у '" + filePath.getFileName() + "'.");
            }

            int payloadLength = segmentLength - 2;
            byte[] payload = inputStream.readNBytes(payloadLength);
            if (payload.length < payloadLength) {
                break;
            }

            // Маркер APP1 (0xFFE1) із заголовком "Exif\0\0"
            if (marker == 0xE1 && exifBytes == null && payload.length >= 8
                    && payload[0] == 'E' && payload[1] == 'x' && payload[2] == 'i'
                    && payload[3] == 'f' && payload[4] == 0 && payload[5] == 0) {
                exifBytes = Arrays.copyOfRange(payload, 6, payload.length);
            }

            // Маркери SOF0..SOF15 (крім DHT/DAC/JPG) містять висоту та ширину кадру
            if (isSofMarker(marker) && payload.length >= 5) {
                height = ((payload[1] & 0xFF) << 8) | (payload[2] & 0xFF);
                width = ((payload[3] & 0xFF) << 8) | (payload[4] & 0xFF);
            }
        }

        return new ParsedContainer(exifBytes, width, height);
    }

    private ParsedContainer parsePngContainer() throws IOException {
        byte[] sig = inputStream.readNBytes(8);
        if (!Arrays.equals(sig, PNG_SIGNATURE)) {
            throw new CorruptedPhotoStreamException(
                    "Файл '" + filePath.getFileName() + "' пошкоджений або не має PNG-сигнатури.");
        }

        byte[] exifBytes = null;
        int width = 0;
        int height = 0;

        while (true) {
            byte[] header = inputStream.readNBytes(8);
            if (header.length == 0) {
                break;
            }
            if (header.length < 8) {
                throw new CorruptedPhotoStreamException("Пошкоджений заголовок чанка PNG у '" + filePath.getFileName() + "'.");
            }

            int length = ByteBuffer.wrap(header, 0, 4).order(ByteOrder.BIG_ENDIAN).getInt();
            if (length < 0 || length > 32 * 1024 * 1024) {
                throw new CorruptedPhotoStreamException("Неприпустимий розмір чанка PNG у '" + filePath.getFileName() + "'.");
            }

            String chunkType = new String(header, 4, 4, StandardCharsets.US_ASCII);
            byte[] data = inputStream.readNBytes(length);
            if (data.length < length) {
                throw new CorruptedPhotoStreamException("Неочікуваний кінець PNG-файлу '" + filePath.getFileName() + "'.");
            }
            if (inputStream.readNBytes(4).length < 4) { // Зчитуємо 4 байти контрольної суми CRC
                throw new CorruptedPhotoStreamException("Відсутня CRC-сума чанка PNG у '" + filePath.getFileName() + "'.");
            }

            if ("IHDR".equals(chunkType) && data.length >= 8) {
                ByteBuffer ihdr = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
                width = ihdr.getInt(0);
                height = ihdr.getInt(4);
            } else if ("eXIf".equals(chunkType)) {
                if (data.length >= 8 && data[0] == 'E' && data[1] == 'x' && data[2] == 'i'
                        && data[3] == 'f' && data[4] == 0 && data[5] == 0) {
                    exifBytes = Arrays.copyOfRange(data, 6, data.length);
                } else {
                    exifBytes = data;
                }
            } else if ("IEND".equals(chunkType)) {
                break;
            }
        }

        return new ParsedContainer(exifBytes, width, height);
    }

    private Map<Integer, String> parseTiffTags(byte[] tiff) {
        Map<Integer, String> tags = new HashMap<>();
        ByteOrder order;
        if (tiff[0] == 'I' && tiff[1] == 'I') {
            order = ByteOrder.LITTLE_ENDIAN;
        } else if (tiff[0] == 'M' && tiff[1] == 'M') {
            order = ByteOrder.BIG_ENDIAN;
        } else {
            return tags;
        }

        ByteBuffer buf = ByteBuffer.wrap(tiff).order(order);
        int magic = buf.getShort(2) & 0xFFFF;
        if (magic != 42) {
            return tags;
        }

        long ifd0OffsetLong = buf.getInt(4) & 0xFFFFFFFFL;
        if (ifd0OffsetLong > Integer.MAX_VALUE) {
            return tags;
        }

        readIfd(buf, (int) ifd0OffsetLong, tags, new HashSet<>());
        return tags;
    }

    private void readIfd(ByteBuffer buf, int offset, Map<Integer, String> tags, Set<Integer> visited) {
        if (offset < 8 || offset + 2 > buf.limit() || !visited.add(offset)) {
            return;
        }

        int entryCount = buf.getShort(offset) & 0xFFFF;
        int entriesStart = offset + 2;

        for (int i = 0; i < entryCount; i++) {
            int entryPos = entriesStart + i * 12;
            if (entryPos + 12 > buf.limit()) {
                break;
            }

            int tag = buf.getShort(entryPos) & 0xFFFF;
            int type = buf.getShort(entryPos + 2) & 0xFFFF;
            int count = buf.getInt(entryPos + 4);
            if (count < 0) {
                continue;
            }

            if (tag == TAG_EXIF_IFD_POINTER) {
                int subIfdOffset = buf.getInt(entryPos + 8);
                readIfd(buf, subIfdOffset, tags, visited);
                continue;
            }

            if (!isTrackedTag(tag)) {
                continue;
            }

            String value = extractTagValue(buf, entryPos + 8, type, count);
            if (value != null && !value.isBlank()) {
                tags.put(tag, value.trim());
            }
        }
    }

    private String extractTagValue(ByteBuffer buf, int valueFieldPos, int type, int count) {
        if (type == 2) { // ASCII рядок
            int dataOffset = (count <= 4) ? valueFieldPos : buf.getInt(valueFieldPos);
            if (dataOffset < 0 || dataOffset + count > buf.limit()) {
                return null;
            }
            byte[] strBytes = new byte[count];
            for (int i = 0; i < count; i++) {
                strBytes[i] = buf.get(dataOffset + i);
            }
            int len = 0;
            while (len < strBytes.length && strBytes[len] != 0) {
                len++;
            }
            return new String(strBytes, 0, len, StandardCharsets.UTF_8);
        }

        if (type == 3 && count >= 1) { // SHORT (2 байти)
            int dataOffset = (count <= 2) ? valueFieldPos : buf.getInt(valueFieldPos);
            if (dataOffset < 0 || dataOffset + 2 > buf.limit()) {
                return null;
            }
            return String.valueOf(buf.getShort(dataOffset) & 0xFFFF);
        }

        if (type == 4 && count >= 1) { // LONG (4 байти)
            int dataOffset = (count == 1) ? valueFieldPos : buf.getInt(valueFieldPos);
            if (dataOffset < 0 || dataOffset + 4 > buf.limit()) {
                return null;
            }
            return String.valueOf(buf.getInt(dataOffset) & 0xFFFFFFFFL);
        }

        return null;
    }

    private boolean isTrackedTag(int tag) {
        return tag == TAG_IMAGE_WIDTH || tag == TAG_IMAGE_HEIGHT
                || tag == TAG_MAKE || tag == TAG_MODEL
                || tag == TAG_ORIENTATION || tag == TAG_SOFTWARE
                || tag == TAG_DATE_TIME || tag == TAG_ISO
                || tag == TAG_DATE_TIME_ORIGINAL || tag == TAG_DATE_TIME_DIGITIZED
                || tag == TAG_EXIF_WIDTH || tag == TAG_EXIF_HEIGHT;
    }

    private boolean isSofMarker(int marker) {
        return (marker >= 0xC0 && marker <= 0xC3)
                || (marker >= 0xC5 && marker <= 0xC7)
                || (marker >= 0xC9 && marker <= 0xCB)
                || (marker >= 0xCD && marker <= 0xCF);
    }

    private String buildCameraOrSource(Map<Integer, String> tags) {
        String make = tags.get(TAG_MAKE);
        String model = tags.get(TAG_MODEL);
        if (make != null && model != null) {
            if (model.toLowerCase().startsWith(make.toLowerCase())) {
                return model;
            }
            return make + " " + model;
        }
        if (model != null) {
            return model;
        }
        if (make != null) {
            return make;
        }
        String software = tags.get(TAG_SOFTWARE);
        if (software != null) {
            return software;
        }
        String orientation = tags.get(TAG_ORIENTATION);
        if (orientation != null) {
            return "Без моделі камери (Orientation=" + orientation + ")";
        }
        return "Не вказано";
    }

    private String firstNonBlank(String fallback, String... candidates) {
        for (String value : candidates) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return fallback;
    }

    private int parseIntOrZero(String raw) {
        if (raw == null) {
            return 0;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            inputStream.close();
            System.out.printf("   [ExifReader] Файловий потік для '%s' автоматично закрито.%n",
                    filePath.getFileName());
        }
    }

    private record ParsedContainer(byte[] tiffExifBytes, int width, int height) {
    }
}
