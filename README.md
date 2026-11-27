# Лабораторна робота №5 — Варіант 25

**Тема:** Використання `Exception`, колекцій (`Java Collections Framework`) та механізмів серіалізації.

## Завдання (Варіант 25)
1. **Завдання 5.2.1 — Валідатор метаданих фотографій (`lab5.photo`):**
   - Власні класи виключень: `UnsupportedFormatException`, `MetadataMissingException` (checked, спадкують `PhotoValidationException extends Exception`), а також `CorruptedPhotoStreamException` (unchecked, спадкує `RuntimeException`).
   - Логіка: реальне потокове зчитування бінарних заголовків і EXIF-даних із файлів на диску (`sample_photos/` або будь-якого шляху, заданого користувачем). Якщо формат не `JPG/PNG` — перехопити системне виключення (`IllegalArgumentException`) та згенерувати власне `UnsupportedFormatException` зі збереженням першопричини (**Exception Chaining**). Використано `try-with-resources` (`ExifReader implements AutoCloseable` із `BufferedInputStream`), `multi-catch` та `finally`.
2. **Завдання 5.2.2 — База даних фільмів «IMDb Lite» (`lab5.imdb`):**
   - Колекція: `TreeSet<Movie>`.
   - Сортування за датою релізу та рейтингом через `Comparable<Movie>` + додатковий `Comparator` (`BY_RATING_DESC`).
   - Поле `transient`: `VideoReplayStream` (тимчасовий потік відеоповтору — не серіалізується і після відновлення з файлу дорівнює `null`).
   - Серіалізація та десеріалізація через `ObjectOutputStream` / `ObjectInputStream` (`Serializable`, `serialVersionUID = 1L`) + інтерактивне консольне CRUD-меню.

---

## Тестові зображення у `sample_photos/`
У папці `sample_photos/` лежать реальні файли з відкритих тестових баз (`ianare/exif-samples`, `python-pillow/Pillow`):
- `Canon_40D.jpg` — реальний JPG із вбудованим EXIF камери Canon EOS 40D;
- `Nikon_D70.jpg` — реальний JPG із вбудованим EXIF камери Nikon D70;
- `exif_sample.png` — реальний PNG із бінарним чанком `eXIf`;
- `hopper.bmp` — реальний BMP (перевірка перехоплення непідтримуваного формату → `UnsupportedFormatException`);
- `no_exif.jpg` — реальний JPG без EXIF-блоку (перевірка `MetadataMissingException`);
- `broken_upload.jpg` — порожній файл розміром 0 байт (перевірка unchecked `CorruptedPhotoStreamException`).

---

## Як запустити у VS Code
1. Відкрийте папку **`lab5_variant25`** у VS Code (`File -> Open Folder... -> lab5_variant25`).
2. Відкрийте файл `src/lab5/app/Main.java` та натисніть **Run** над методом `main`.

Або через термінал:
```bash
javac -d out \
  src/lab5/photo/exception/*.java \
  src/lab5/photo/model/*.java \
  src/lab5/photo/service/*.java \
  src/lab5/imdb/model/*.java \
  src/lab5/imdb/service/*.java \
  src/lab5/app/*.java
java -cp out lab5.app.Main
```

---

## План захисту лабораторної роботи (шпаргалка)

### 1 завдання: Валідатор метаданих фотографій (`lab5.photo`)
1. **Що сказати про задачу:**
   - Модуль перевіряє реальні фотографії з диска (`sample_photos/` або будь-який шлях користувача) на формат (`JPG`/`JPEG`/`PNG`) та наявність бінарного EXIF-блоку.
2. **Які файли показати у коді:**
   - **`lab5.photo.exception`** (ієрархія виключень):
     - `PhotoValidationException` → базове **checked** виключення (`extends Exception`).
     - `UnsupportedFormatException` і `MetadataMissingException` → обов'язкові власні класи за варіантом 25 (checked). У `UnsupportedFormatException` є конструктор з `Throwable cause` для **Exception Chaining**.
     - `CorruptedPhotoStreamException` → власне **unchecked** виключення (`extends RuntimeException`) для порожнього (0 байт) або відсутнього файлу.
   - **`ExifReader.java`**:
     - Реалізує **`AutoCloseable`** і відкриває реальний `BufferedInputStream` через `Files.newInputStream(...)`, щоб потік автоматично закривався у `try-with-resources`.
     - Парсить справжні бінарні заголовки: у JPEG шукає маркер `APP1 (0xFFE1)` із `"Exif\0\0"` та `SOF` для роздільної здатності; у PNG — чанки `IHDR` та `eXIf`; далі розбирає таблицю TIFF IFD (`ByteOrder` `II`/`MM`).
   - **`PhotoMetadataValidator.java`**:
     - Якщо файл порожній (`<= 0` байт) — кидає unchecked `CorruptedPhotoStreamException`.
     - У `try { SupportedImageFormat.parseExtension(...); } catch (IllegalArgumentException cause)` **перехоплює системне виключення і кидає власне `UnsupportedFormatException` із `cause`** (вимога варіанта 25).
     - Відкриває потік у `try (ExifReader reader = new ExifReader(...))` (`try-with-resources`).
     - У `runBatchDemo()` покажіть **`multi-catch`** (`catch (UnsupportedFormatException | MetadataMissingException e)`), перевірку `e.getCause()`, окремий `catch (CorruptedPhotoStreamException e)` і блок **`finally`**.
3. **Що показати в запущеній програмі (пункти `1` і `2`):**
   - Натисніть **`1`** → пройде пакетна перевірка 6 реальних файлів із `sample_photos/`:
     - `Canon_40D.jpg`, `Nikon_D70.jpg`, `exif_sample.png` → `[OK]` (реальна камера/джерело, дата, роздільна здатність, ISO) + лог автоматичного закриття `[ExifReader]`.
     - `hopper.bmp` → `[ПОМИЛКА CHECKED] UnsupportedFormatException` + `Першопричина (Exception Chaining): IllegalArgumentException`.
     - `no_exif.jpg` → `[ПОМИЛКА CHECKED] MetadataMissingException` (блок EXIF відсутній у JPEG).
     - `broken_upload.jpg` → `[ПОМИЛКА UNCHECKED] CorruptedPhotoStreamException` (0 байт).
   - Натисніть **`2`** (якщо попросить викладач) → введіть назву файлу, наприклад `Canon_40D.jpg`, або перетягніть будь-яку картинку з комп'ютера.

---

### 2 завдання: База даних фільмів «IMDb Lite» (`lab5.imdb`)
1. **Що сказати про задачу:**
   - Система зберігає каталог фільмів у відсортованій колекції `TreeSet<Movie>`, підтримує CRUD-операції з консолі, альтернативне сортування через `Comparator` та збереження/відновлення через бінарну серіалізацію.
2. **Які файли показати у коді:**
   - **`VideoReplayStream.java`**:
     - Допоміжний клас тимчасового потоку відеоповтору; навмисно **не реалізує `Serializable`**, бо це тимчасовий сесійний ресурс у пам'яті.
   - **`Movie.java`**:
     - `implements Serializable, Comparable<Movie>`, оголошено `private static final long serialVersionUID = 1L;`.
     - Поле **`private transient VideoReplayStream videoReplayStream;`** — позначене `transient`, тому ігнорується під час запису у файл і після десеріалізації стає `null`.
     - Метод **`compareTo(Movie other)`**: сортує за `releaseDate` (зростання) → `rating` (спадання) → `id` (щоб `TreeSet` не вважав різні фільми з однаковою датою й рейтингом дублікатами).
   - **`MovieDatabase.java`**:
     - Колекція **`private TreeSet<Movie> movies = new TreeSet<>();`**.
     - Статичний компаратор **`BY_RATING_DESC`** для сортування виключно за спаданням рейтингу IMDb.
     - В **`updateMovie(...)`**: спочатку викликається `movies.remove(target)`, потім змінюються поля (`rating`/`title`), і `movies.add(target)` — інакше `TreeSet` не перемістить елемент у дереві при зміні рейтингу.
     - **`saveToFile`** (`ObjectOutputStream`) та **`loadFromFile`** (`ObjectInputStream`) через `try-with-resources`.
3. **Що показати в запущеній програмі (пункт `3` → підменю IMDb Lite):**
   - Натисніть **`1`** → природне сортування `TreeSet` (зверніть увагу на два фільми від `2024-03-01`: `Дюна` з рейтингом `8.5` стоїть вище за `Космонавта` `5.7`) + видно активний `Потік повтору`.
   - Натисніть **`2`** → топ фільмів за рейтингом (`Comparator`).
   - Натисніть **`3` / `4` / `5`** (для демонстрації CRUD) — наприклад, додайте фільм (`3`: ID `6`, `Темний лицар`, `Кримінал`, `2008-07-18`, `9.0`, `152`), оновіть (`4`) чи видаліть (`5`).
   - Натисніть **`8`** → **Авто-демо серіалізації та `transient`**: збереже у `movies_db.ser`, очистить пам'ять (`розмір = 0`), прочитає з диска й покаже, що фільми повернулися, а `Потік повтору: [null — transient поле не серіалізується]`.
   - Натисніть **`9`** → повторно ініціалізує `transient`-потоки в пам'яті (перевірте через **`1`**).

---

### UML-діаграма класів
Відкрийте **`uml/class_diagram.puml`** (для `plantuml.com/plantuml`) або перегляньте діаграму нижче через прев'ю `README.md` (`Ctrl+Shift+V` із розширенням *Markdown Preview Mermaid Support*).

---

## UML-діаграма класів (Mermaid)
```mermaid
classDiagram
    class PhotoValidationException {
        -long serialVersionUID$
    }
    class UnsupportedFormatException {
        -String actualFormat
        +getActualFormat() String
    }
    class MetadataMissingException {
        -String missingTag
        +getMissingTag() String
    }
    class CorruptedPhotoStreamException {
        -long serialVersionUID$
    }
    class PhotoFile {
        -Path filePath
        +getFileName() String
        +getFileSizeBytes() long
    }
    class ExifReader {
        -Path filePath
        -InputStream inputStream
        -boolean closed
        +readMetadata() ExifMetadata
        +close() void
    }
    class PhotoMetadataValidator {
        +resolveSamplePhotosDir() Path
        +validateAndReadExif(photo: PhotoFile) ExifMetadata
        +runBatchDemo() void
    }
    class VideoReplayStream {
        -String streamUrl
        -int bitrateKbps
        -boolean active
    }
    class Movie {
        -int id
        -String title
        -String genre
        -LocalDate releaseDate
        -double rating
        -int durationMinutes
        -VideoReplayStream videoReplayStream
        +initReplayStream() void
        +compareTo(other: Movie) int
    }
    class MovieDatabase {
        +Comparator~Movie~ BY_RATING_DESC$
        -TreeSet~Movie~ movies
        +addMovie(movie: Movie) boolean
        +updateMovie(id: int, title: String, rating: double) boolean
        +removeById(id: int) boolean
        +saveToFile(filePath: String) void
        +loadFromFile(filePath: String) void
    }

    PhotoValidationException <|-- UnsupportedFormatException
    PhotoValidationException <|-- MetadataMissingException
    PhotoMetadataValidator ..> ExifReader
    ExifReader ..> PhotoFile
    PhotoMetadataValidator ..> UnsupportedFormatException
    PhotoMetadataValidator ..> MetadataMissingException
    PhotoMetadataValidator ..> CorruptedPhotoStreamException
    Movie o-- VideoReplayStream
    MovieDatabase o-- Movie
```
