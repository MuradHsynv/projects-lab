package webhooks;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/** Keeps undelivered webhooks as one file each, so they survive a restart. */
public class UndeliveredStore {

    private static final String EXTENSION = ".properties";

    private final Path dir;

    public UndeliveredStore(Path dir) throws IOException {
        this.dir = Files.createDirectories(dir);
    }

    /** Replaces the file of an earlier failure of the same webhook to the same receiver. */
    public void save(Undelivered undelivered) throws IOException {
        Properties properties = new Properties();
        properties.setProperty("receiver", undelivered.receiver().toString());
        properties.setProperty("id", undelivered.webhook().id());
        properties.setProperty("type", undelivered.webhook().type());
        properties.setProperty("body", undelivered.webhook().body());
        properties.setProperty("reason", undelivered.reason());
        properties.setProperty("attempts", String.valueOf(undelivered.attempts()));
        properties.setProperty("updatedAt", undelivered.updatedAt().toString());

        // Written under another name first, so a crash can't leave half a webhook behind
        Path temporary = Files.createTempFile(dir, "writing", ".tmp");
        try (Writer writer = Files.newBufferedWriter(temporary)) {
            properties.store(writer, null);
        }
        Files.move(temporary, fileOf(undelivered), StandardCopyOption.ATOMIC_MOVE);
    }

    /** All undelivered webhooks, the oldest first. */
    public List<Undelivered> list() throws IOException {
        List<Path> files;
        try (Stream<Path> all = Files.list(dir)) {
            files = all.filter(file -> file.toString().endsWith(EXTENSION)).toList();
        }
        List<Undelivered> undelivered = new ArrayList<>();
        for (Path file : files) {
            undelivered.add(read(file));
        }
        undelivered.sort(Comparator.comparing(Undelivered::updatedAt));
        return undelivered;
    }

    public void remove(Undelivered undelivered) throws IOException {
        Files.deleteIfExists(fileOf(undelivered));
    }

    private static Undelivered read(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        }
        return new Undelivered(
                URI.create(properties.getProperty("receiver")),
                new Webhook(properties.getProperty("id"), properties.getProperty("type"), properties.getProperty("body")),
                properties.getProperty("reason"),
                Integer.parseInt(properties.getProperty("attempts")),
                Instant.parse(properties.getProperty("updatedAt")));
    }

    /** Named after a hash, because an id can contain characters that aren't safe in a file name. */
    private Path fileOf(Undelivered undelivered) {
        String key = undelivered.receiver() + "\n" + undelivered.webhook().id();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return dir.resolve(HexFormat.of().formatHex(hash) + EXTENSION);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java platform must support SHA-256", e);
        }
    }
}
