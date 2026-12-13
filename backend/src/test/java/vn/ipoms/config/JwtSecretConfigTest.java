package vn.ipoms.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.FileSystemResource;

import vn.ipoms.security.JwtTokenProvider;

/** The shipped configuration has a JWT key only in profile dev; elsewhere JWT_SECRET must be set. */
class JwtSecretConfigTest {
    private static final String SECRET = "${app.jwt.secret}";

    @Test
    void stagingWithoutJwtSecretCannotResolveTheKey() throws IOException {
        var resolver = resolver(Map.of(), "application-staging.yml", "application.yml");

        assertThatThrownBy(() -> resolver.resolveRequiredPlaceholders(SECRET))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("JWT_SECRET");
    }

    @Test
    void stagingUsesJwtSecret() throws IOException {
        var resolver = resolver(Map.of("JWT_SECRET", "from-env"), "application-staging.yml", "application.yml");

        assertThat(resolver.resolveRequiredPlaceholders(SECRET)).isEqualTo("from-env");
    }

    @Test
    void devStartsWithItsOwnKey() throws IOException {
        var resolver = resolver(Map.of(), "application-dev.yml", "application.yml");

        assertThat(new JwtTokenProvider(resolver.resolveRequiredPlaceholders(SECRET), 1000L)).isNotNull();
    }

    /** First file wins, as a profile file does over application.yml. The machine environment is left out on purpose. */
    private static PropertySourcesPropertyResolver resolver(Map<String, Object> env, String... files) throws IOException {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addLast(new MapPropertySource("env", env));
        for (String file : files) {
            new YamlPropertySourceLoader().load(file, new FileSystemResource("src/main/resources/" + file))
                    .forEach(sources::addLast);
        }
        return new PropertySourcesPropertyResolver(sources);
    }
}
