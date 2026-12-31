import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class Database {

    private Connection connect() throws SQLException {

        return DriverManager.getConnection(
            "jdbc:sqlite:readora-manual.db"
        );
    }

    public Database() throws SQLException {

        try (
            Connection c = connect();
            Statement s = c.createStatement()
        ) {

            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS reading_list (

                    id INTEGER PRIMARY KEY,
                    title TEXT NOT NULL,
                    author TEXT NOT NULL,
                    genre TEXT NOT NULL,
                    mood TEXT NOT NULL,
                    purpose TEXT NOT NULL,
                    minutes INTEGER NOT NULL,
                    cover_id INTEGER NOT NULL,

                    status TEXT NOT NULL
                        DEFAULT 'Want to read',

                    progress INTEGER NOT NULL
                        DEFAULT 0
                        CHECK (progress BETWEEN 0 AND 100)

                )
                """);
        }
    }

    public record Entry(
        Book book,
        String status,
        int progress
    ) {}

    public List<Entry> all() throws SQLException {

        List<Entry> list = new ArrayList<>();

        try (
            Connection c = connect();

            Statement s = c.createStatement();

            ResultSet r = s.executeQuery(
                "SELECT * FROM reading_list ORDER BY title"
            )
        ) {

            while (r.next()) {

                Book b = new Book(

                    r.getLong("id"),
                    r.getString("title"),
                    r.getString("author"),
                    r.getString("genre"),
                    r.getString("mood"),
                    r.getString("purpose"),
                    r.getInt("minutes"),
                    r.getInt("cover_id")

                );

                list.add(

                    new Entry(
                        b,
                        r.getString("status"),
                        r.getInt("progress")
                    )

                );
            }
        }

        return list;
    }

    private boolean execute(
        String sql,
        Object... values
    ) throws SQLException {

        try (
            Connection c = connect();

            PreparedStatement s =
                c.prepareStatement(sql)
        ) {

            for (int i = 0; i < values.length; i++) {

                s.setObject(i + 1, values[i]);

            }

            return s.executeUpdate() > 0;
        }
    }


    public boolean save(Book b) throws SQLException {

        return execute("""
            INSERT INTO reading_list (

                id,
                title,
                author,
                genre,
                mood,
                purpose,
                minutes,
                cover_id

            )

            VALUES (?, ?, ?, ?, ?, ?, ?, ?)

            ON CONFLICT(id) DO NOTHING
            """,

            b.id(),
            b.title(),
            b.author(),
            b.genre(),
            b.mood(),
            b.purpose(),
            b.readingMinutes(),
            b.coverId()

        );
    }

    public boolean update(
        long id,
        String status,
        int progress
    ) throws SQLException {

        if (
            progress < 0 ||
            progress > 100 ||

            !List.of(
                "Want to read",
                "Reading",
                "Finished"
            ).contains(status)

        ) {
            return false;
        }

        if (
            status.equals("Finished") ||
            progress == 100
        ) {

            status = "Finished";
            progress = 100;

        } else if (progress > 0) {

            status = "Reading";

        }

        return execute(

            "UPDATE reading_list SET status=?, progress=? WHERE id=?",

            status,
            progress,
            id

        );
    }


    public boolean remove(long id)
        throws SQLException {

        return execute(

            "DELETE FROM reading_list WHERE id=?",

            id

        );
    }
}