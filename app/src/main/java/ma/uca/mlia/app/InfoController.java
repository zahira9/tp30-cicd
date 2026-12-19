package ma.uca.mlia.app;

import java.time.OffsetDateTime;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InfoController {

    private final String applicationName;
    private final String build;

    public InfoController(
            @Value("${spring.application.name:tp30-cicd-service}") String applicationName,
            @Value("${app.build:local}") String build) {
        this.applicationName = applicationName;
        this.build = build;
    }

    @GetMapping("/api/hello")
    public Map<String, Object> hello() {
        return Map.of(
                "application", applicationName,
                "build", build,
                "message", "Pipeline CI/CD opérationnel",
                "timestamp", OffsetDateTime.now().toString());
    }
}
