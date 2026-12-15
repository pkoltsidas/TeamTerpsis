package gr.team.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class TeamAppApplication {

    public static void main(String[] args) {
        SpringApplication.run(TeamAppApplication.class, args);
    }
}
