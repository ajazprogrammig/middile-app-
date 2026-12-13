package com.cmart.billing.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class AppConfigProperties {

    private static volatile Map<String, Object> config = Collections.emptyMap();

    @PostConstruct
    public void loadConfig() throws Exception {
        JsonMapper mapper = new JsonMapper();
        TypeReference<LinkedHashMap<String, Object>> type = new TypeReference<>() {};
        Path path = Path.of("config", "config.json");

        Map<String, Object> parsed = null;
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                parsed = mapper.readValue(in, type);
            }
        } else {
            ClassPathResource cp = new ClassPathResource("config/config.json");
            if (cp.exists()) {
                try (InputStream in = cp.getInputStream()) {
                    parsed = mapper.readValue(in, type);
                }
            }
        }

        config = Optional.ofNullable(parsed)
                .map(Collections::unmodifiableMap)
                .orElseGet(Collections::emptyMap);
    }

    public static Object getConfig(String key) {
        return config.get(key);
    }
}