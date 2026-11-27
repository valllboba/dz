package lab5.app;

import lab5.imdb.model.Movie;
import lab5.imdb.service.MovieDatabase;
import lab5.photo.exception.CorruptedPhotoStreamException;
import lab5.photo.exception.MetadataMissingException;
import lab5.photo.exception.UnsupportedFormatException;
import lab5.photo.model.ExifMetadata;
import lab5.photo.model.PhotoFile;
import lab5.photo.service.PhotoMetadataValidator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Stream;

/**
 * Головний клас консольної програми для Лабораторної роботи №5 (Варіант 25).
 * Об'єднує:
 * - Завдання 5.2.1: Валідатор метаданих фотографій (Exception Handling + реальні файли JPG/PNG).
 * - Завдання 5.2.2: База даних фільмів IMDb Lite (TreeSet, Comparable/Comparator, Серіалізація, CRUD).
 */
public class Main {
    private static final String DEFAULT_DB_FILE = "movies_db.ser";

    public static void main(String[] args) {
        PhotoMetadataValidator photoValidator = new PhotoMetadataValidator();
        MovieDatabase movieDatabase = new MovieDatabase();
        movieDatabase.seedSampleMovies();

        try (Scanner scanner = new Scanner(System.in)) {
            boolean running = true;
            while (running) {
                printMainMenu();
                if (!scanner.hasNextLine()) {
                    break;
                }
                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1" -> photoValidator.runBatchDemo();
                    case "2" -> runManualPhotoValidation(scanner, photoValidator);
                    case "3" -> runImdbMenu(scanner, movieDatabase);
                    case "0" -> {
                        System.out.println("Роботу програми завершено.");
                        running = false;
                    }
                    default -> System.out.println("Невірний пункт меню. Оберіть від 0 до 3.");
                }
            }
        }
    }

    private static void printMainMenu() {
        System.out.println("\n================ ЛАБОРАТОРНА РОБОТА №5 (ВАРІАНТ 25) ================");
        System.out.println("1 - Завдання 5.2.1: Авто-демо валідатора реальних фото (sample_photos/)");
        System.out.println("2 - Завдання 5.2.1: Перевірити файл фотографії з диска за шляхом");
        System.out.println("3 - Завдання 5.2.2: Меню бази даних фільмів IMDb Lite (TreeSet + Серіалізація)");
        System.out.println("0 - Вихід");
        System.out.print("Ваш вибір: ");
    }

    /**
     * Інтерактивна перевірка реального файлу фотографії з диска для завдання 5.2.1.
     */
    private static void runManualPhotoValidation(Scanner scanner, PhotoMetadataValidator validator) {
        Path samplesDir = validator.resolveSamplePhotosDir();
        System.out.println("\n--- Перевірка реального файлу фотографії ---");
        if (Files.isDirectory(samplesDir)) {
            System.out.print("Доступні файли у sample_photos/: ");
            try (Stream<Path> stream = Files.list(samplesDir)) {
                List<String> names = stream
                        .filter(Files::isRegularFile)
                        .map(p -> p.getFileName().toString())
                        .sorted()
                        .toList();
                System.out.println(String.join(", ", names));
            } catch (IOException ignored) {
                System.out.println("(не вдалося прочитати список)");
            }
        }

        System.out.print("Введіть шлях або назву файлу (наприклад, Canon_40D.jpg або /шлях/до/foto.jpg): ");
        String rawInput = scanner.nextLine().trim();
        // Прибираємо лапки, якщо файл перетягнули в термінал
        if ((rawInput.startsWith("\"") && rawInput.endsWith("\""))
                || (rawInput.startsWith("'") && rawInput.endsWith("'"))) {
            rawInput = rawInput.substring(1, rawInput.length() - 1).trim();
        }
        if (rawInput.isEmpty()) {
            System.out.println("Шлях не може бути порожнім.");
            return;
        }

        Path resolvedPath = Path.of(rawInput);
        if (!Files.exists(resolvedPath) && Files.exists(samplesDir.resolve(rawInput))) {
            resolvedPath = samplesDir.resolve(rawInput);
        }

        PhotoFile photo = new PhotoFile(resolvedPath);
        System.out.println("Аналізуємо файл: " + photo);
        try {
            ExifMetadata metadata = validator.validateAndReadExif(photo);
            System.out.println("[OK] Фотографію успішно перевірено: " + metadata);
        } catch (UnsupportedFormatException | MetadataMissingException e) {
            System.out.println("[ПОМИЛКА CHECKED] " + e.getClass().getSimpleName() + ": " + e.getMessage());
            if (e.getCause() != null) {
                System.out.println("   Першопричина (Exception Chaining): "
                        + e.getCause().getClass().getSimpleName() + " — " + e.getCause().getMessage());
            }
        } catch (CorruptedPhotoStreamException e) {
            System.out.println("[ПОМИЛКА UNCHECKED] " + e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            System.out.println("[FINALLY] Перевірку файлу '" + photo.getFileName() + "' завершено.");
        }
    }

    /**
     * Консольне CRUD-меню для бази даних фільмів IMDb Lite (завдання 5.2.2).
     */
    private static void runImdbMenu(Scanner scanner, MovieDatabase db) {
        boolean inSubmenu = true;
        while (inSubmenu) {
            printImdbMenu(db.size());
            if (!scanner.hasNextLine()) {
                break;
            }
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> printMovieList(
                        db.getAllMoviesSortedByDateAndRating(),
                        "Фільми у TreeSet (природний порядок: дата релізу + рейтинг)"
                );
                case "2" -> printMovieList(
                        db.getMoviesSortedByRatingOnly(),
                        "Топ фільмів (сортування через Comparator за рейтингом)"
                );
                case "3" -> handleAddMovie(scanner, db);
                case "4" -> handleUpdateMovie(scanner, db);
                case "5" -> handleDeleteMovie(scanner, db);
                case "6" -> handleSaveDatabase(db);
                case "7" -> handleLoadDatabase(db);
                case "8" -> runSerializationDemo(db);
                case "9" -> {
                    db.restoreTransientStreams();
                    System.out.println("Тимчасові transient-потоки відеоповтору повторно ініціалізовано.");
                }
                case "0" -> inSubmenu = false;
                default -> System.out.println("Невірний вибір. Оберіть пункт від 0 до 9.");
            }
        }
    }

    private static void printImdbMenu(int count) {
        System.out.printf("%n--- БАЗА ДАНИХ ФІЛЬМІВ IMDb LITE (записів у TreeSet: %d) ---%n", count);
        System.out.println("1 - Показати всі фільми (Comparable: дата релізу + рейтинг)");
        System.out.println("2 - Показати топ фільмів (Comparator: спадання рейтингу)");
        System.out.println("3 - Додати новий фільм (Create)");
        System.out.println("4 - Оновити назву та рейтинг фільму за ID (Update)");
        System.out.println("5 - Видалити фільм за ID (Delete)");
        System.out.println("6 - Серіалізувати базу у файл (" + DEFAULT_DB_FILE + ")");
        System.out.println("7 - Десеріалізувати базу з файлу (" + DEFAULT_DB_FILE + ")");
        System.out.println("8 - Авто-демо серіалізації та transient-поля");
        System.out.println("9 - Відновити transient-потоки відеоповтору");
        System.out.println("0 - Назад у головне меню");
        System.out.print("Ваш вибір: ");
    }

    private static void printMovieList(List<Movie> list, String title) {
        System.out.println("\n" + title + ":");
        if (list.isEmpty()) {
            System.out.println("   (База даних порожня)");
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            System.out.printf("%d. %s%n", i + 1, list.get(i));
        }
    }

    private static void handleAddMovie(Scanner scanner, MovieDatabase db) {
        try {
            System.out.print("Введіть ID (ціле > 0): ");
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.print("Назва фільму: ");
            String title = scanner.nextLine().trim();
            System.out.print("Жанр: ");
            String genre = scanner.nextLine().trim();
            System.out.print("Дата релізу (YYYY-MM-DD): ");
            LocalDate releaseDate = LocalDate.parse(scanner.nextLine().trim());
            System.out.print("Рейтинг IMDb (0.0 - 10.0): ");
            double rating = Double.parseDouble(scanner.nextLine().trim().replace(',', '.'));
            System.out.print("Тривалість у хвилинах: ");
            int duration = Integer.parseInt(scanner.nextLine().trim());

            Movie movie = new Movie(id, title, genre, releaseDate, rating, duration);
            if (db.addMovie(movie)) {
                System.out.println("Фільм успішно додано до TreeSet.");
            } else {
                System.out.println("Не вдалося додати: фільм із ID " + id + " вже існує.");
            }
        } catch (DateTimeParseException e) {
            System.out.println("Помилка формату дати. Очікується YYYY-MM-DD (наприклад, 2024-03-01).");
        } catch (IllegalArgumentException e) {
            System.out.println("Помилка даних: " + e.getMessage());
        }
    }

    private static void handleUpdateMovie(Scanner scanner, MovieDatabase db) {
        try {
            System.out.print("Введіть ID фільму для оновлення: ");
            int id = Integer.parseInt(scanner.nextLine().trim());
            System.out.print("Нова назва фільму: ");
            String newTitle = scanner.nextLine().trim();
            System.out.print("Новий рейтинг (0.0 - 10.0): ");
            double newRating = Double.parseDouble(scanner.nextLine().trim().replace(',', '.'));

            if (db.updateMovie(id, newTitle, newRating)) {
                System.out.println("Дані фільму оновлено, порядок у TreeSet перебудовано.");
            } else {
                System.out.println("Фільм із ID " + id + " не знайдено.");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Помилка оновлення: " + e.getMessage());
        }
    }

    private static void handleDeleteMovie(Scanner scanner, MovieDatabase db) {
        try {
            System.out.print("Введіть ID фільму для видалення: ");
            int id = Integer.parseInt(scanner.nextLine().trim());
            if (db.removeById(id)) {
                System.out.println("Фільм з ID " + id + " видалено з бази.");
            } else {
                System.out.println("Фільм із ID " + id + " не знайдено.");
            }
        } catch (NumberFormatException e) {
            System.out.println("Помилка: ID має бути цілим числом.");
        }
    }

    private static void handleSaveDatabase(MovieDatabase db) {
        try {
            db.saveToFile(DEFAULT_DB_FILE);
            System.out.println("Колекцію TreeSet<Movie> успішно серіалізовано у файл '" + DEFAULT_DB_FILE + "'.");
        } catch (IOException e) {
            System.out.println("Помилка запису у файл: " + e.getMessage());
        }
    }

    private static void handleLoadDatabase(MovieDatabase db) {
        try {
            db.loadFromFile(DEFAULT_DB_FILE);
            System.out.println("Колекцію успішно десеріалізовано з файлу '" + DEFAULT_DB_FILE + "'.");
            printMovieList(db.getAllMoviesSortedByDateAndRating(),
                    "Відновлені фільми (зверніть увагу на transient-поле)");
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Помилка читання файлу: " + e.getMessage());
        }
    }

    /**
     * Наочна демонстрація серіалізації: збереження, очищення пам'яті, завантаження та перевірка transient.
     */
    private static void runSerializationDemo(MovieDatabase db) {
        System.out.println("\n=== ДЕМОНСТРАЦІЯ СЕРІАЛІЗАЦІЇ ТА TRANSIENT ===");
        try {
            System.out.println("1) Поточний стан до серіалізації (transient-потік активний):");
            printMovieList(db.getAllMoviesSortedByDateAndRating(), "У пам'яті");

            db.saveToFile(DEFAULT_DB_FILE);
            System.out.println("\n2) Базу збережено у '" + DEFAULT_DB_FILE + "' через ObjectOutputStream.");

            db.clearInMemory();
            System.out.println("3) Колекцію в оперативній пам'яті очищено (розмір = " + db.size() + ").");

            db.loadFromFile(DEFAULT_DB_FILE);
            System.out.println("4) Базу відновлено з файлу через ObjectInputStream (розмір = " + db.size() + ").");
            printMovieList(db.getAllMoviesSortedByDateAndRating(),
                    "Після десеріалізації (transient VideoReplayStream == null)");
        } catch (IOException | ClassNotFoundException e) {
            System.out.println("Помилка демонстрації серіалізації: " + e.getMessage());
        }
    }
}
