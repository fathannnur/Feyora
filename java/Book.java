import java.util.List;
import java.util.Locale;

public record Book(

    long id,
    String title,
    String author,
    String genre,
    String mood,
    String purpose,
    int readingMinutes,
    int coverId

) {

    public static final List<Book> CATALOG = List.of(

        new Book(
            1,
            "Alster Lake",
            "Auryn Vientania",
            "Fiction",
            "Reflective",
            "Entertainment",
            20,
            0
        ),

        new Book(
            2,
            "Atomic Habits",
            "James Clear",
            "Self Development",
            "Motivated",
            "Personal growth",
            20,
            0
        ),

        new Book(
            3,
            "The Psychology of Money",
            "Morgan Housel",
            "Finance",
            "Curious",
            "Personal growth",
            20,
            0
        ),

        new Book(
            4,
            "The Little Prince",
            "Antoine de Saint-Exupery",
            "Fiction",
            "Calm",
            "Entertainment",
            15,
            0
        ),

        new Book(
            5,
            "The Alchemist",
            "Paulo Coelho",
            "Fiction",
            "Motivated",
            "Inspiration",
            30,
            0
        ),

        new Book(
            6,
            "Deep Work",
            "Cal Newport",
            "Self Development",
            "Focused",
            "Academic",
            30,
            0
        ),

        new Book(
            7,
            "The Midnight Library",
            "Matt Haig",
            "Fiction",
            "Reflective",
            "Entertainment",
            30,
            0
        ),

        new Book(
            8,
            "A Brief History of Time",
            "Stephen Hawking",
            "Science",
            "Curious",
            "Academic",
            45,
            0
        ),

        new Book(
            9,
            "The Pragmatic Programmer",
            "David Thomas and Andrew Hunt",
            "Technology",
            "Focused",
            "Academic",
            30,
            0
        ),

        new Book(
            10,
            "Educated",
            "Tara Westover",
            "Memoir",
            "Reflective",
            "Inspiration",
            45,
            0
        )
    );

    public boolean matches(String q, String filter) {

        String text = title + " " + author + " " + genre;

        return (filter.isBlank()
                || genre.equalsIgnoreCase(filter))

                && text.toLowerCase(Locale.ROOT)
                .contains(q.strip().toLowerCase(Locale.ROOT));
    }

    public String coverUrl() {

        return coverId > 0
            ? "https://covers.openlibrary.org/b/id/"
                + coverId + "-M.jpg"
            : "";
    }

    public String sourceUrl() {

        return id < 0
            ? "https://openlibrary.org/works/OL"
                + (-id) + "W"
            : "";
    }
}