package org.ssd.project.logic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.sound.midi.MidiSystem;

public final class RecordingLibrary {

    public record Entry(Path file, String name, LocalDateTime created, long durationMs) {}

    private static final DateTimeFormatter FILE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter LABEL_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM HH:mm:ss");

    private static Path directory = Paths.get("data", "recordings", "guest");

    private RecordingLibrary() {}

    public static synchronized void useOwner(String owner) {
        String safe =
                owner == null || owner.isBlank()
                        ? "guest"
                        : owner.replaceAll("[^A-Za-z0-9_-]", "_");
        directory = Paths.get("data", "recordings", safe);
    }

    public static synchronized Path newFile() {
        return directory.resolve(LocalDateTime.now().format(FILE_FORMAT) + ".mid");
    }

    public static synchronized List<Entry> list() {
        List<Entry> entries = new ArrayList<>();
        if (!Files.isDirectory(directory)) return entries;
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(f -> f.getFileName().toString().endsWith(".mid"))
                    .forEach(f -> toEntry(f).ifPresent(entries::add));
        } catch (IOException e) {
            return entries;
        }
        entries.sort(Comparator.comparing(Entry::created).reversed());
        return entries;
    }

    public static synchronized boolean delete(Path file) {
        try {
            return Files.deleteIfExists(file);
        } catch (IOException e) {
            return false;
        }
    }

    private static Optional<Entry> toEntry(Path file) {
        try {
            String fileName = file.getFileName().toString();
            String base = fileName.substring(0, fileName.length() - 4);
            LocalDateTime created = LocalDateTime.parse(base, FILE_FORMAT);
            long ms = MidiSystem.getSequence(file.toFile()).getMicrosecondLength() / 1000;
            return Optional.of(new Entry(file, created.format(LABEL_FORMAT), created, ms));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
