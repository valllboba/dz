package lab5.imdb.service;

import lab5.imdb.model.Movie;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * Сервіс керування базою даних фільмів IMDb Lite на основі TreeSet<Movie>.
 * Забезпечує CRUD-операції, альтернативне сортування через Comparator та бінарну серіалізацію.
 */
public class MovieDatabase {

    /**
     * Додатковий Comparator для сортування фільмів передусім за спаданням рейтингу IMDb.
     */
    public static final Comparator<Movie> BY_RATING_DESC =
            Comparator.comparingDouble(Movie::getRating).reversed()
                    .thenComparing(Movie::getReleaseDate)
                    .thenComparingInt(Movie::getId);

    private TreeSet<Movie> movies = new TreeSet<>();

    /**
     * Заповнює базу початковим набором фільмів для демонстрації.
     */
    public void seedSampleMovies() {
        movies.clear();
        // Два фільми мають однакову дату релізу (2024-03-01), щоб показати вторинне сортування за рейтингом
        addMovie(new Movie(1, "Тіні забутих предків", "Драма", LocalDate.of(1965, 9, 4), 8.2, 97));
        addMovie(new Movie(2, "Матриця", "Фантастика", LocalDate.of(1999, 3, 31), 8.7, 136));
        addMovie(new Movie(3, "Інтерстеллар", "Фантастика", LocalDate.of(2014, 11, 7), 8.7, 169));
        addMovie(new Movie(4, "Космонавт", "Фантастика", LocalDate.of(2024, 3, 1), 5.7, 107));
        addMovie(new Movie(5, "Дюна: Частина друга", "Фантастика", LocalDate.of(2024, 3, 1), 8.5, 166));
    }

    /**
     * Create: додає новий фільм у TreeSet, якщо ID ще не зайнятий.
     */
    public boolean addMovie(Movie movie) {
        if (movie == null || findById(movie.getId()) != null) {
            return false;
        }
        return movies.add(movie);
    }

    /**
     * Read: повертає список фільмів у природному порядку TreeSet (за датою релізу та рейтингом).
     */
    public List<Movie> getAllMoviesSortedByDateAndRating() {
        return new ArrayList<>(movies);
    }

    /**
     * Read: повертає копію списку фільмів, відсортовану через Comparator за спаданням рейтингу.
     */
    public List<Movie> getMoviesSortedByRatingOnly() {
        List<Movie> sorted = new ArrayList<>(movies);
        sorted.sort(BY_RATING_DESC);
        return sorted;
    }

    /**
     * Пошук фільму за унікальним ідентифікатором.
     */
    public Movie findById(int id) {
        for (Movie movie : movies) {
            if (movie.getId() == id) {
                return movie;
            }
        }
        return null;
    }

    /**
     * Update: оновлює назву та рейтинг фільму.
     * Оскільки rating бере участь у compareTo(), фільм спочатку видаляється з TreeSet,
     * змінюється і додається назад, щоб дерево коректно перебудувало позицію елемента.
     */
    public boolean updateMovie(int id, String newTitle, double newRating) {
        Movie target = findById(id);
        if (target == null) {
            return false;
        }
        movies.remove(target);
        try {
            target.setTitle(newTitle);
            target.setRating(newRating);
        } finally {
            movies.add(target);
        }
        return true;
    }

    /**
     * Delete: видаляє фільм із бази за ID.
     */
    public boolean removeById(int id) {
        Movie target = findById(id);
        if (target == null) {
            return false;
        }
        return movies.remove(target);
    }

    /**
     * Очищує колекцію у пам'яті (корисно для демонстрації відновлення з файлу).
     */
    public void clearInMemory() {
        movies.clear();
    }

    public int size() {
        return movies.size();
    }

    /**
     * Повторно ініціалізує transient-потоки відеоповтору для всіх фільмів після десеріалізації.
     */
    public void restoreTransientStreams() {
        for (Movie movie : movies) {
            movie.initReplayStream();
        }
    }

    /**
     * Серіалізує всю колекцію TreeSet<Movie> у бінарний файл.
     */
    public void saveToFile(String filePath) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filePath))) {
            oos.writeObject(movies);
        }
    }

    /**
     * Десеріалізує колекцію TreeSet<Movie> із бінарного файлу.
     */
    public void loadFromFile(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filePath))) {
            Object loaded = ois.readObject();
            if (!(loaded instanceof TreeSet<?> rawSet)) {
                throw new IOException("Файл не містить очікувану колекцію TreeSet<Movie>.");
            }
            TreeSet<Movie> restored = new TreeSet<>();
            for (Object item : rawSet) {
                if (!(item instanceof Movie movie)) {
                    throw new IOException("У серіалізованій колекції виявлено сторонній об'єкт.");
                }
                restored.add(movie);
            }
            this.movies = restored;
        }
    }
}
