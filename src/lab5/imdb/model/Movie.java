package lab5.imdb.model;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Модель фільму для бази даних IMDb Lite (Завдання 5.2.2, Варіант 25).
 * Реалізує Serializable (для збереження у файл) та Comparable (для сортування в TreeSet
 * за датою релізу та рейтингом).
 */
public class Movie implements Serializable, Comparable<Movie> {
    private static final long serialVersionUID = 1L;

    private final int id;
    private String title;
    private String genre;
    private final LocalDate releaseDate;
    private double rating;
    private final int durationMinutes;

    // Поле transient ігнорується механізмом серіалізації (після завантаження з файлу стає null)
    private transient VideoReplayStream videoReplayStream;

    public Movie(int id, String title, String genre, LocalDate releaseDate,
                 double rating, int durationMinutes) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID фільму має бути додатним числом.");
        }
        if (releaseDate == null) {
            throw new IllegalArgumentException("Дата релізу не може бути порожньою.");
        }
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Тривалість фільму має бути більшою за 0 хвилин.");
        }
        this.id = id;
        setTitle(title);
        setGenre(genre);
        this.releaseDate = releaseDate;
        setRating(rating);
        this.durationMinutes = durationMinutes;
        initReplayStream();
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public final void setTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Назва фільму не може бути порожньою.");
        }
        this.title = title.trim();
    }

    public String getGenre() {
        return genre;
    }

    public final void setGenre(String genre) {
        if (genre == null || genre.isBlank()) {
            throw new IllegalArgumentException("Жанр фільму не може бути порожнім.");
        }
        this.genre = genre.trim();
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public double getRating() {
        return rating;
    }

    public final void setRating(double rating) {
        if (rating < 0.0 || rating > 10.0) {
            throw new IllegalArgumentException("Рейтинг IMDb має бути в діапазоні від 0.0 до 10.0.");
        }
        this.rating = rating;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public VideoReplayStream getVideoReplayStream() {
        return videoReplayStream;
    }

    /**
     * Ініціалізує тимчасовий потік відеоповтору в оперативній пам'яті.
     */
    public final void initReplayStream() {
        this.videoReplayStream = new VideoReplayStream(
                "rtsp://imdb-lite.local/replay/movie-" + id,
                4500,
                true
        );
    }

    /**
     * Природний порядок сортування для TreeSet<Movie>:
     * 1) за датою релізу (від старіших до новіших),
     * 2) за рейтингом (від вищого до нижчого),
     * 3) за ID (щоб різні фільми з однаковою датою й рейтингом не вважалися дублікатами).
     */
    @Override
    public int compareTo(Movie other) {
        int dateCmp = this.releaseDate.compareTo(other.releaseDate);
        if (dateCmp != 0) {
            return dateCmp;
        }
        int ratingCmp = Double.compare(other.rating, this.rating);
        if (ratingCmp != 0) {
            return ratingCmp;
        }
        return Integer.compare(this.id, other.id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Movie movie)) {
            return false;
        }
        return id == movie.id
                && Double.compare(rating, movie.rating) == 0
                && Objects.equals(releaseDate, movie.releaseDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, releaseDate, rating);
    }

    @Override
    public String toString() {
        String streamInfo = (videoReplayStream != null)
                ? videoReplayStream.toString()
                : "[null — transient поле не серіалізується]";
        return String.format(
                "ID:%-3d | %-26s | Жанр: %-11s | Реліз: %s | IMDb: %4.1f | %3d хв | Потік повтору: %s",
                id, title, genre, releaseDate, rating, durationMinutes, streamInfo
        );
    }
}
