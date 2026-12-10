package booklog.book.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import jakarta.servlet.http.Part;

public final class BookCoverStorage {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    public static final String INVALID_COVER = "5MB 이하의 JPG 또는 PNG 이미지 한 장을 선택해 주세요.";
    private static final long MAX_PIXELS = 48_000_000;
    private static final Path ROOT = Path.of(System.getProperty("user.home"), ".booklog", "covers");

    public record Cover(String storageKey, String mimeType, byte[] bytes) {
    }

    private BookCoverStorage() {
    }

    public static Cover readUpload(Collection<Part> parts) throws IOException {
        Part upload = null;
        for (Part part : parts) {
            if (part.getSubmittedFileName() == null) {
                continue;
            }
            if (!"cover".equals(part.getName()) || upload != null) {
                throw invalidCover();
            }
            upload = part;
        }
        if (upload == null || (upload.getSubmittedFileName().isEmpty() && upload.getSize() == 0)) {
            return null;
        }
        if (upload.getSize() <= 0 || upload.getSize() > MAX_BYTES) {
            throw invalidCover();
        }

        String name = upload.getSubmittedFileName().toLowerCase(Locale.ROOT);
        byte[] bytes;
        try (var input = upload.getInputStream()) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw invalidCover();
        }
        String format = imageFormat(bytes);
        if ("png".equals(format) && name.endsWith(".png")) {
            return new Cover(UUID.randomUUID() + ".png", "image/png", bytes);
        }
        if ("jpeg".equals(format) && (name.endsWith(".jpg") || name.endsWith(".jpeg"))) {
            return new Cover(UUID.randomUUID() + ".jpg", "image/jpeg", bytes);
        }
        throw invalidCover();
    }

    private static String imageFormat(byte[] bytes) {
        try (var image = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) {
                throw invalidCover();
            }
            var reader = readers.next();
            try {
                reader.setInput(image, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!"png".equals(format) && !"jpeg".equals(format)) {
                    throw invalidCover();
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
                    throw invalidCover();
                }
                var parameters = reader.getDefaultReadParam();
                int step = Math.max(1, Math.ceilDiv(Math.max(width, height), 1024));
                parameters.setSourceSubsampling(step, step, 0, 0);
                reader.addIIOReadWarningListener((source, warning) -> {
                    throw invalidCover();
                });
                reader.read(0, parameters);
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException invalidImage) {
            throw invalidCover();
        }
    }

    public static void write(Cover cover) throws IOException {
        Path path = pathFor(cover.storageKey());
        Files.createDirectories(ROOT);
        var file = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (file) {
            file.write(cover.bytes());
        } catch (IOException | RuntimeException error) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException cleanupError) {
                error.addSuppressed(cleanupError);
            }
            throw error;
        }
    }

    public static InputStream open(String storageKey) throws IOException {
        return Files.newInputStream(pathFor(storageKey));
    }

    public static void deleteIfExists(String storageKey) throws IOException {
        Files.deleteIfExists(pathFor(storageKey));
    }

    public static List<String> olderStoredKeys(Instant cutoff) throws IOException {
        if (!Files.exists(ROOT)) {
            return List.of();
        }
        List<String> keys = new ArrayList<>();
        try (var directory = Files.newDirectoryStream(ROOT)) {
            for (Path path : directory) {
                String key = path.getFileName().toString();
                if (validStorageKey(key) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                        && Files.getLastModifiedTime(path, LinkOption.NOFOLLOW_LINKS).toInstant().isBefore(cutoff)) {
                    keys.add(key);
                }
            }
        }
        return List.copyOf(keys);
    }

    private static Path pathFor(String storageKey) throws IOException {
        if (!validStorageKey(storageKey)) {
            throw new IOException("Invalid cover storage key");
        }
        return ROOT.resolve(storageKey);
    }

    private static boolean validStorageKey(String key) {
        return key != null && key.matches("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\.(?:jpg|png)");
    }

    private static IllegalArgumentException invalidCover() {
        return new IllegalArgumentException(INVALID_COVER);
    }
}
