package com.example.ci.info;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes which build is running. The pipeline injects GIT_COMMIT into the image,
 * so the footer of the UI proves exactly which commit was deployed.
 */
@RestController
public class InfoController {

    private final ObjectProvider<BuildProperties> buildProperties;
    private final String commit;

    public InfoController(ObjectProvider<BuildProperties> buildProperties,
                          @Value("${app.commit:unknown}") String commit) {
        this.buildProperties = buildProperties;
        this.commit = commit;
    }

    @GetMapping("/api/info")
    public Map<String, String> info() {
        BuildProperties build = buildProperties.getIfAvailable();
        Map<String, String> info = new LinkedHashMap<>();
        info.put("name", build != null ? build.getName() : "ci-web-app");
        info.put("version", build != null ? build.getVersion() : "dev");
        info.put("commit", commit.length() > 7 ? commit.substring(0, 7) : commit);
        return info;
    }
}
