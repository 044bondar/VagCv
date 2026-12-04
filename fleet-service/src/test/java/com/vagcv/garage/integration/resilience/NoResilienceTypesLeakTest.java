package com.vagcv.garage.integration.resilience;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Контролери й сервіси «не знають» про Resilience4j: його типи імпортуються лише в пакеті integration.resilience. */
class NoResilienceTypesLeakTest {

    private static final Pattern FORBIDDEN = Pattern.compile("^import\\s+(static\\s+)?io\\.github\\.resilience4j\\..*;", Pattern.MULTILINE);

    @Test
    void resilience4jTypesStayInsideTheDecoratorPackage() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            List<Path> offenders = files
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.toString().replace('\\', '/').contains("/integration/resilience/"))
                    .filter(p -> {
                        try {
                            return FORBIDDEN.matcher(Files.readString(p)).find();
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
            assertThat(offenders).as("only integration.resilience may import Resilience4j").isEmpty();
        }
    }
}
