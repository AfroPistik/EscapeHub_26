package com.team.mission.finalarchive;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Pattern;

/** Φορτώνει final-archives/{missionId}.properties. Νέα αποστολή = νέο αρχείο, όχι νέος κώδικας. */
@Component
public class FinalArchiveRepository {

    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]+");

    public Optional<FinalArchive> forMission(String missionId) {
        if (missionId == null || !SAFE_ID.matcher(missionId).matches()) {
            return Optional.empty();
        }
        ClassPathResource resource = new ClassPathResource("final-archives/" + missionId + ".properties");
        if (!resource.exists()) {
            return Optional.empty();
        }
        Properties props = new Properties();
        try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Optional.of(new FinalArchive(
                required(props, "title", missionId),
                required(props, "text", missionId),
                required(props, "victory", missionId)));
    }

    private static String required(Properties props, String key, String missionId) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing '" + key + "' in final archive of " + missionId);
        }
        return value;
    }
}