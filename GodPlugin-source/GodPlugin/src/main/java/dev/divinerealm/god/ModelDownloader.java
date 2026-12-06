package dev.divinerealm.god;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Downloads and unpacks a Vosk speech model zip. Blocking: call it from an async task. */
final class ModelDownloader {

    private static final long MAX_BYTES = 2L * 1024 * 1024 * 1024; // refuse absurdly large archives

    private ModelDownloader() {
    }

    static void download(String url, File targetDir) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            throw new IOException("Download failed: HTTP " + response.statusCode());
        }

        Path parent = targetDir.getParentFile().toPath();
        Path temp = parent.resolve(targetDir.getName() + ".download");
        deleteTree(temp);
        Files.createDirectories(temp);

        try (InputStream body = response.body(); ZipInputStream zip = new ZipInputStream(body)) {
            long total = 0;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                // the zip has one top folder (vosk-model-small-en-us-0.15/): drop it
                String name = entry.getName().replace('\\', '/');
                int slash = name.indexOf('/');
                if (slash < 0) continue;
                String relative = name.substring(slash + 1);
                if (relative.isEmpty()) continue;

                Path out = temp.resolve(relative).normalize();
                if (!out.startsWith(temp)) {
                    throw new IOException("Unsafe path in zip: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(zip, out, StandardCopyOption.REPLACE_EXISTING);
                    total += Files.size(out);
                    if (total > MAX_BYTES) throw new IOException("Archive is too large.");
                }
            }
        } catch (IOException | RuntimeException ex) {
            deleteTree(temp);
            throw ex;
        }

        if (!Files.isDirectory(temp.resolve("am"))) {
            deleteTree(temp);
            throw new IOException("That zip doesn't look like a Vosk model (no 'am' folder).");
        }

        deleteTree(targetDir.toPath());
        Files.move(temp, targetDir.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path p : (Iterable<Path>) walk.sorted(Comparator.reverseOrder())::iterator) {
                Files.deleteIfExists(p);
            }
        }
    }
}
