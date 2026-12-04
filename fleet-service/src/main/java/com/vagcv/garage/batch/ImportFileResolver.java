package com.vagcv.garage.batch;

import com.vagcv.garage.exception.NotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * П.12: захист від path traversal. Клієнт передає ЛИШЕ ім'я файлу, шлях ми будуємо самі.
 * Три рубежі:
 *  1) білий список: ^[A-Za-z0-9][A-Za-z0-9_-]{0,79}\.csv$ - жодних '/', '\', '..', ':', %, пробілів, NUL;
 *  2) normalize() + startsWith(baseDir): результат обов'язково всередині теки імпорту;
 *  3) toRealPath(): розкриває symlink-и, тож посилання всередині теки на зовнішній файл теж відхиляється.
 */
@Component
public class ImportFileResolver {

    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,79}\\.csv$");

    private final Path baseDir;

    public ImportFileResolver(ImportProperties properties) {
        this.baseDir = properties.directory().toAbsolutePath().normalize();
    }

    /** @return справжній (real) шлях до файлу всередині теки імпорту */
    public Path resolve(String fileName) {
        if (fileName == null || !SAFE_NAME.matcher(fileName).matches()) {
            throw new InvalidImportFileException(
                    "Invalid file name: only a plain name like 'vehicles-1.csv' is allowed (letters, digits, '_' and '-', extension .csv)");
        }
        Path candidate = baseDir.resolve(fileName).normalize();
        if (!candidate.startsWith(baseDir)) {
            throw new InvalidImportFileException("File is outside the import directory");
        }
        if (!Files.isRegularFile(candidate)) {
            throw new NotFoundException("Import file '" + fileName + "' not found");
        }
        try {
            Path real = candidate.toRealPath();
            if (!real.startsWith(baseDir.toRealPath())) {
                throw new InvalidImportFileException("File is outside the import directory");
            }
            return real;
        } catch (IOException e) {
            throw new NotFoundException("Import file '" + fileName + "' is not readable");
        }
    }
}
