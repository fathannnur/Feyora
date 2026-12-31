import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

import jakarta.servlet.http.*;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;


@org.springframework.stereotype.Controller
public class Controller {

    private final Database db;
    private final RestClient http;

    public Controller(Database db) {

        this.db = db;

        var factory =
            new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(4000);
        factory.setReadTimeout(10000);

        http = RestClient.builder()

            .requestFactory(factory)

            .defaultHeader(
                "User-Agent",
                "FeyoraStudentProject/1.0"
            )

            .build();
    }


    @GetMapping("/health")
    @ResponseBody

    public String health() {

        return "Feyora is running!";
    }


    @GetMapping("/api/books")
    @ResponseBody

    public List<Book> books() {

        return Book.CATALOG;
    }


    @GetMapping("/api/reading-list")
    @ResponseBody

    public List<Database.Entry> readingList()
        throws SQLException {

        return db.all();
    }


    @JsonIgnoreProperties(ignoreUnknown = true)

    public record Search(
        List<Doc> docs
    ) {}


    @JsonIgnoreProperties(ignoreUnknown = true)

    public record Doc(

        String key,
        String title,
        List<String> author_name,
        Integer cover_i,
        List<String> subject

    ) {}


    private List<Book> online(

        String q,
        String genre,
        HttpSession session

    ) {

        String subject = switch (genre) {

            case "Self Development" -> "Self-help";

            case "Technology" -> "Computers";

            case "Memoir" -> "Biography";

            default -> genre;
        };


        String query = q.strip();

        if (!subject.isBlank()) {

            query += " subject:\"" + subject + "\"";
        }

        if (query.isBlank()) {

            return List.of();
        }


        Search result = http.get()

            .uri(
                "https://openlibrary.org/search.json?q={q}&limit=10"
                + "&fields=key,title,author_name,cover_i,subject",

                query.strip()
            )

            .retrieve()

            .body(Search.class);


        Map<Long, Book> found =
            new LinkedHashMap<>();


        if (
            result != null &&
            result.docs() != null
        ) {

            for (Doc d : result.docs()) {

                if (
                    d == null ||
                    d.title() == null ||
                    d.key() == null ||

                    !d.key().matches(
                        "/works/OL[1-9][0-9]{0,16}W"
                    )

                ) {
                    continue;
                }


                long id = -Long.parseLong(

                    d.key().substring(
                        9,
                        d.key().length() - 1
                    )

                );


                String author = first(
                    d.author_name(),
                    "Unknown author"
                );


                String category = genre.isBlank()

                    ? first(d.subject(), "Other")

                    : genre;


                Book b = new Book(

                    id,
                    d.title(),
                    author,
                    category,
                    "Not tagged",
                    "Not tagged",
                    0,

                    d.cover_i() == null
                        ? 0
                        : d.cover_i()

                );

                found.put(id, b);
            }
        }


        session.setAttribute(
            "onlineBooks",
            found
        );

        return List.copyOf(found.values());
    }


    private String first(

        List<String> values,
        String fallback

    ) {

        if (
            values == null ||
            values.isEmpty() ||
            values.getFirst() == null
        ) {

            return fallback;
        }

        return values.getFirst();
    }


    public record Match(

        long bookId,
        int score,
        List<String> reasons

    ) {}


    public record Reply(

        List<Match> recommendations

    ) {}


    public record Pick(

        Book book,
        int score,
        List<String> reasons

    ) {}


    private List<Pick> recommend(

        List<Book> candidates,
        Map<String, String> p

    ) {

        var prefs = Map.of(

            "genre",
            p.getOrDefault("genre", ""),

            "mood",
            p.getOrDefault("mood", ""),

            "purpose",
            p.getOrDefault("purpose", ""),

            "minutes",
            p.getOrDefault("minutes", "0")

        );


        Reply reply = http.post()

            .uri(
                "http://127.0.0.1:4567/recommend"
            )

            .contentType(
                MediaType.APPLICATION_JSON
            )

            .body(

                Map.of(
                    "books", candidates,
                    "preferences", prefs
                )

            )

            .retrieve()

            .body(Reply.class);


        if (
            reply == null ||
            reply.recommendations() == null
        ) {

            throw new IllegalStateException(
                "Invalid Ruby response"
            );
        }


        List<Pick> picks = new ArrayList<>();


        for (Match m : reply.recommendations()) {

            for (Book b : candidates) {

                if (b.id() == m.bookId()) {

                    picks.add(

                        new Pick(
                            b,
                            m.score(),
                            m.reasons()
                        )

                    );

                    break;
                }
            }
        }

        return picks;
    }


    @GetMapping("/")

    public String home(

        @RequestParam Map<String, String> p,

        @CookieValue(
            value = "readoraLang",
            defaultValue = "en"
        )
        String previous,

        @CookieValue(value = "readoraTheme", defaultValue = "light") String oldTheme,
        @RequestParam(value = "detail", required = false) Long detailId,

        HttpServletResponse response,
        HttpSession session,
        Model model

    ) throws SQLException {


        boolean indo = "id".equals(

            p.getOrDefault("lang", previous)

        );

        String lang = indo ? "id" : "en";


        if (p.containsKey("lang")) {

            Cookie cookie = new Cookie(
                "readoraLang",
                lang
            );

            cookie.setPath("/");
            cookie.setMaxAge(31536000);
            cookie.setHttpOnly(true);

            response.addCookie(cookie);
        }


        String q = p.getOrDefault(
            "q", ""
        ).strip();


        String filter = p.getOrDefault(
            "catalogGenre", ""
        );


        boolean search = "true".equals(
            p.get("online")
        );


        boolean show = "true".equals(
            p.get("recommend")
        );


        boolean include = "true".equals(
            p.get("includeOnline")
        );


        List<Book> catalog = books()

            .stream()

            .filter(
                b -> search || b.matches(q, filter)
            )

            .toList();


        List<Book> results = List.of();


        List<Book> candidates =
            new ArrayList<>(books());


        try {

            if (search) {

                results = online(
                    q,
                    filter,
                    session
                );

            } else if (show && include) {

                String genre = p.getOrDefault(
                    "genre", ""
                );


                if (genre.isBlank()) {

                    genre = switch (
                        p.getOrDefault("purpose", "")
                    ) {

                        case "Academic" ->
                            "Science";

                        case "Personal growth" ->
                            "Self Development";

                        case "Inspiration" ->
                            "Memoir";

                        case "Entertainment" ->
                            "Fiction";

                        default -> "";
                    };
                }


                if (!genre.isBlank()) {

                    candidates.addAll(

                        online(
                            "",
                            genre,
                            session
                        )

                    );
                }
            }

        } catch (RestClientException ex) {

            model.addAttribute(

                "onlineNotice",

                indo
                    ? "Open Library belum tersedia."
                    : "Open Library is unavailable."

            );
        }


        List<Pick> picks = List.of();


        if (show) {

            try {

                picks = recommend(
                    candidates,
                    p
                );

            } catch (
                RestClientException |
                IllegalStateException ex
            ) {

                model.addAttribute(

                    "recommendationError",

                    indo
                        ? "Cek layanan Ruby di port 4567."
                        : "Check Ruby on port 4567."

                );
            }
        }


        var list = db.all();


        model.addAttribute(
            "appName",
            "Feyora"
        );

        model.addAttribute(
            "lang",
            lang
        );

        model.addAttribute(
            "indo",
            indo
        );

        model.addAttribute(
            "filters",
            p
        );

        model.addAttribute(
            "catalog",
            catalog
        );

        model.addAttribute(
            "totalBooks",
            books().size()
        );

        model.addAttribute(
            "onlineResults",
            results
        );

        model.addAttribute(
            "onlineSearch",
            search
        );

        model.addAttribute(
            "showRecommendations",
            show
        );

        model.addAttribute(
            "recommendations",
            picks
        );

        model.addAttribute(
            "readingList",
            list
        );


        model.addAttribute(

            "savedIds",

            list.stream()

                .map(e -> e.book().id())

                .collect(Collectors.toSet())

        );


        model.addAttribute(

            "finishedCount",

            list.stream()

                .filter(
                    e -> e.progress() == 100
                )

                .count()

        );


        model.addAttribute(

            "genres",

            books().stream()

                .map(Book::genre)
                .distinct()
                .sorted()
                .toList()

        );


        model.addAttribute(

            "moods",

            books().stream()

                .map(Book::mood)
                .distinct()
                .sorted()
                .toList()

        );

        model.addAttribute(

            "purposes",

            books().stream()

                .map(Book::purpose)
                .distinct()
                .sorted()
                .toList()

        );

        boolean dark = "dark".equals(
    p.getOrDefault("theme", oldTheme)
);

if (p.containsKey("theme")) {
    Cookie theme = new Cookie(
        "readoraTheme",
        dark ? "dark" : "light"
    );

    theme.setPath("/");
    theme.setMaxAge(31536000);
    theme.setHttpOnly(true);

    response.addCookie(theme);
}

model.addAttribute("dark", dark);

if (detailId != null) {
    long id = detailId;

    Book selected = books().stream()
        .filter(b -> b.id() == id)
        .findFirst()
        .orElse(null);

    if (selected == null) {
        selected = list.stream()
            .map(Database.Entry::book)
            .filter(b -> b.id() == id)
            .findFirst()
            .orElse(null);
    }

    if (selected == null &&
        session.getAttribute("onlineBooks") instanceof Map<?, ?> found &&
        found.get(id) instanceof Book onlineBook) {

        selected = onlineBook;
    }

    if (selected == null) {
        model.addAttribute("missingBook", true);
    } else {
        model.addAttribute("bookDetail", selected);
        model.addAttribute("synopsis", synopsis(selected, indo));
    }
}


        return "index";
    }


    @PostMapping("/reading-list/{id}/save")

    public String save(

        @PathVariable("id") long id,

        HttpSession session,

        RedirectAttributes flash

    ) throws SQLException {


        Book book = books()

            .stream()

            .filter(b -> b.id() == id)

            .findFirst()

            .orElse(null);


        // Mencari buku dari hasil online

        if (

            id < 0 &&

            session.getAttribute("onlineBooks")
                instanceof Map<?, ?> found &&

            found.get(id) instanceof Book onlineBook

        ) {

            book = onlineBook;
        }


        boolean ok = book != null && db.save(book);


        flash.addFlashAttribute(

            "message",

            ok ? "saved" : "duplicateOrExpired"

        );


        return "redirect:/#reading-list";
    }



    @PostMapping("/reading-list/{id}/update")

    public String update(

        @PathVariable("id") long id,

        @RequestParam("status") String status,

        @RequestParam("progress") int progress,

        RedirectAttributes flash

    ) throws SQLException {


        boolean ok = db.update(
            id,
            status,
            progress
        );


        flash.addFlashAttribute(

            "message",

            ok ? "updated" : "invalid"

        );


        return "redirect:/#reading-list";
    }


    @PostMapping("/reading-list/{id}/remove")

    public String remove(

        @PathVariable("id") long id,

        RedirectAttributes flash

    ) throws SQLException {


        flash.addFlashAttribute(

            "message",

            db.remove(id) ? "removed" : "notFound"

        );


        return "redirect:/#reading-list";
    }

@JsonIgnoreProperties(ignoreUnknown = true)
public record Work(Object description) {}

private String synopsis(Book b, boolean indo) {

    String empty = indo
        ? "Sinopsis belum tersedia."
        : "No synopsis available.";

    if (b.id() < 0) {
        try {
            Work work = http.get()
                .uri(b.sourceUrl() + ".json")
                .retrieve()
                .body(Work.class);

            Object value = work == null
                ? null
                : work.description();

            if (value instanceof Map<?, ?> data) {
                value = data.get("value");
            }

            return value instanceof String text && !text.isBlank()
                ? text.strip()
                : empty;

        } catch (RestClientException ex) {
            return indo
                ? "Gagal memuat sinopsis. Coba lagi nanti."
                : "Could not load the synopsis. Please try again.";
        }
    }

    return switch ((int) b.id()) {

        case 1 -> indo
            ? "Alea kehilangan buku favoritnya di perpustakaan. Saat seseorang mengembalikannya, obrolan tentang tokoh kesayangannya membuka jalan menuju kisah cinta yang tak ia duga."
            : "Alea leaves her favorite book at the library. When a stranger returns it, a conversation about her favorite character sparks an unexpected romance.";

        case 2 -> indo
            ? "James Clear menjelaskan cara membangun kebiasaan kecil, menghilangkan kebiasaan buruk, dan menciptakan perubahan positif melalui tindakan sederhana yang dilakukan secara konsisten."
            : "James Clear explains how small daily habits can create meaningful changes and help people build better routines over time.";

        case 3 -> indo
            ? "Mengapa dua orang dengan penghasilan serupa bisa mengambil keputusan keuangan yang berbeda? Morgan Housel membahas pengaruh pengalaman, emosi, dan keberuntungan terhadap cara kita mengelola uang."
            : "Why do people with similar incomes make different financial choices? Morgan Housel explores the roles of experience, emotion, and luck.";

        case 4 -> indo
            ? "Seorang pilot terdampar di gurun dan bertemu pangeran kecil dari planet lain. Kisah perjalanannya mengajak sang pilot memahami arti persahabatan, cinta, dan kehidupan."
            : "A stranded pilot meets a little prince from another planet. His stories invite the pilot to reconsider friendship, love, and life.";

        case 5 -> indo
            ? "Santiago, seorang penggembala muda, melakukan perjalanan untuk menemukan harta karun yang muncul dalam mimpinya. Perjalanan tersebut mengajarkannya tentang keberanian dan makna sebuah impian."
            : "A young shepherd named Santiago sets out to find a treasure from his dreams. His journey teaches him about courage and the meaning of pursuing a dream.";

        case 6 -> indo
            ? "Cal Newport membahas cara meningkatkan konsentrasi dan produktivitas melalui pekerjaan yang membutuhkan fokus penuh di tengah berbagai gangguan digital."
            : "Cal Newport explores how focused work can improve productivity and help people develop valuable skills in a distracted world.";

        case 7 -> indo
            ? "Nora menemukan perpustakaan misterius yang menyimpan berbagai kemungkinan kehidupannya. Setiap buku memberinya kesempatan untuk melihat kehidupan yang mungkin ia jalani jika mengambil keputusan berbeda."
            : "Nora discovers a mysterious library filled with different versions of her life. Each book allows her to explore the consequences of choices she never made.";

        case 8 -> indo
            ? "Stephen Hawking mengajak pembaca memahami asal-usul alam semesta, konsep ruang dan waktu, serta berbagai misteri tentang lubang hitam."
            : "Stephen Hawking explores the origin of the universe, the nature of space and time, and the mysteries surrounding black holes.";

        case 9 -> indo
            ? "David Thomas dan Andrew Hunt membagikan prinsip pemrograman, cara menyelesaikan masalah, dan teknik menulis kode yang mudah dikembangkan."
            : "David Thomas and Andrew Hunt share practical programming principles, problem-solving techniques, and ways to write adaptable code.";

        case 10 -> indo
            ? "Tara Westover tumbuh di keluarga yang hidup terisolasi tanpa pendidikan sekolah formal. Perjuangannya memperoleh pendidikan mengubah cara ia memahami keluarga dan dirinya sendiri."
            : "Tara Westover grows up in an isolated family without formal schooling. Her pursuit of education changes how she understands her family and herself.";

        default -> empty;
    };
}

}