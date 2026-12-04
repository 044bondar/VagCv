package com.vagcv.garage.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vagcv.garage.exception.NotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** П.12: імена, що намагаються вийти за межі теки імпорту, відхиляються ДО будь-якого доступу до диска. */
class ImportFileResolverTest {

    @TempDir
    Path root;

    private Path importDir;
    private ImportFileResolver resolver;

    @BeforeEach
    void setUp() throws IOException {
        importDir = Files.createDirectory(root.resolve("import"));
        Files.writeString(importDir.resolve("good-file_1.csv"), "vin\n");
        Files.writeString(root.resolve("secret.csv"), "top secret\n");          // поза текою імпорту
        resolver = new ImportFileResolver(new ImportProperties(importDir, 5, 3));
    }

    @Test
    void plainNameInsideDirectoryIsAccepted() throws IOException {
        Path resolved = resolver.resolve("good-file_1.csv");

        assertThat(resolved.getFileName()).hasToString("good-file_1.csv");
        assertThat(resolved).startsWith(importDir.toRealPath());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "../secret.csv", "..\\secret.csv", "..", "../../etc/passwd", "sub/good-file_1.csv", "/etc/passwd",
            "C:\\Windows\\win.ini", "C:/x.csv", "%2e%2e%2fsecret.csv", "..%2Fsecret.csv", "good-file_1.csv\u0000.txt",
            "good-file_1.txt", "good-file_1", "..csv", ".hidden.csv", "a..b.csv", "good file.csv", "good-file_1.csv ",
            "good-file_1.CSV", "\\\\server\\share\\x.csv", "file:///etc/passwd"})
    void dangerousNamesAreRejected(String name) {
        assertThatThrownBy(() -> resolver.resolve(name)).isInstanceOf(InvalidImportFileException.class);
    }

    @Test
    void missingFileIsNotFound_notAnInternalError() {
        assertThatThrownBy(() -> resolver.resolve("absent.csv")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void errorMessageDoesNotRevealServerPaths() {
        assertThatThrownBy(() -> resolver.resolve("../secret.csv"))
                .hasMessageNotContaining(root.toString())
                .hasMessageNotContaining("import");
    }

    @Test
    void symlinkPointingOutsideIsRejected() throws IOException {
        Path link = importDir.resolve("link.csv");
        try {
            Files.createSymbolicLink(link, root.resolve("secret.csv"));
        } catch (UnsupportedOperationException | IOException | SecurityException e) {
            return;      // у Windows без прав на symlink - перевірка неможлива, пропускаємо
        }

        assertThatThrownBy(() -> resolver.resolve("link.csv")).isInstanceOf(InvalidImportFileException.class);
    }
}
