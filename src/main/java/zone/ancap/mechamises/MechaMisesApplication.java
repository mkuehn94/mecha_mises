package zone.ancap.mechamises;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import zone.ancap.mechamises.infrastructure.admin.adapter.in.FirstApiKey;

@SpringBootApplication
public class MechaMisesApplication {

    public static void main(String[] args) {
        if (args.length > 0 && "--first-api-key".equals(args[0])) {
            FirstApiKey.run(args);
            return;
        }
        SpringApplication.run(MechaMisesApplication.class, args);
    }
}
