package com.vagcv.garage.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Архітектурна перевірка: типи транспорту імпортуються лише в пакеті integration.* (адаптери). */
class NoTransportTypesLeakTest {

    private static final Pattern FORBIDDEN =
            Pattern.compile("^import\\s+.*(FeignException|RestClientException|StatusRuntimeException|StatusException).*;",
                    Pattern.MULTILINE);

    @Test
    void restOfApplicationNeverImportsTransportExceptions() throws IOException {
        Path root = Path.of("src/main/java");
        try (Stream<Path> files = Files.walk(root)) {
            List<Path> offenders = files
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.toString().replace('\\', '/').contains("/integration/"))
                    .filter(p -> {
                        try {
                            return FORBIDDEN.matcher(Files.readString(p)).find();
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
            assertThat(offenders).as("files outside integration.* must not import transport exception types").isEmpty();
        }
    }
}
