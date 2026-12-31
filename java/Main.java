import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

@SpringBootConfiguration
@EnableAutoConfiguration
@Import({Controller.class, Database.class})

public class Main {

    public static void main(String[] args) {

        SpringApplication app =
            new SpringApplication(Main.class);

        app.setDefaultProperties(Map.of(
            "server.address", "127.0.0.1",
            "server.port", "8080",
            "server.servlet.session.tracking-modes", "cookie"
        ));

        app.run(args);
    }
}