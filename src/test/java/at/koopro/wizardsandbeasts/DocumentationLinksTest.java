package at.koopro.wizardsandbeasts;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the documentation tree navigable after files move (documentation/README.md, "Moving a document").
 *
 * <p>Two kinds of reference are checked. A Markdown link from one document to another document or to an
 * image must resolve. And every {@code documentation/…​.md} path named anywhere in code, resources, CI or the
 * build script must exist, because those comments are how a reader gets from a class to its design.
 *
 * <p>Links from a document into source code are deliberately not checked: audits and history pages record
 * classes that have since been deleted, and that record is the point of keeping them.
 */
class DocumentationLinksTest {

    private static final Path DOCS = Path.of("documentation");
    private static final Pattern MARKDOWN_LINK = Pattern.compile("\\]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)");
    private static final Pattern DOC_TARGET = Pattern.compile("(?i).*\\.(md|png|jpe?g|gif)$");
    private static final Pattern DOC_PATH_MENTION = Pattern.compile("documentation/[\\w./-]+?\\.md");

    @Test
    void everyLinkBetweenDocumentsResolves() {
        List<String> broken = new ArrayList<>();
        List<Path> pages = new ArrayList<>(markdownUnder(DOCS));
        pages.add(Path.of("README.md"));
        for (Path page : pages) {
            Matcher link = MARKDOWN_LINK.matcher(read(page));
            while (link.find()) {
                String target = link.group(1);
                if (target.startsWith("#") || target.startsWith("/") || target.matches("^[a-z]+:.*")) continue;
                String file = target.split("#", 2)[0];
                if (!DOC_TARGET.matcher(file).matches()) continue;
                Path base = page.getParent() == null ? Path.of("") : page.getParent();
                Path resolved = base.resolve(file).normalize();
                if (!Files.exists(resolved)) broken.add(page + " -> " + target);
            }
        }
        assertTrue(broken.isEmpty(), "broken documentation links:\n  " + String.join("\n  ", broken));
    }

    @Test
    void everyDocumentNamedInCodeExists() {
        List<String> missing = new ArrayList<>();
        for (Path root : List.of(Path.of("src"), Path.of(".github"), Path.of("build.gradle"))) {
            for (Path file : filesUnder(root)) {
                String text = readOrNull(file);
                if (text == null) continue;
                Matcher mention = DOC_PATH_MENTION.matcher(text);
                while (mention.find()) {
                    if (!Files.exists(Path.of(mention.group()))) missing.add(file + " names " + mention.group());
                }
            }
        }
        assertTrue(missing.isEmpty(), "code points at documents that do not exist:\n  " + String.join("\n  ", missing));
    }

    private static List<Path> markdownUnder(Path root) {
        return filesUnder(root).stream().filter(p -> p.toString().endsWith(".md")).toList();
    }

    private static List<Path> filesUnder(Path root) {
        if (Files.isRegularFile(root)) return List.of(root);
        if (!Files.isDirectory(root)) return List.of();
        try (Stream<Path> walk = Files.walk(root)) {
            return walk.filter(Files::isRegularFile).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Binary files (textures, sounds) are skipped rather than failing the scan. */
    private static String readOrNull(Path file) {
        String name = file.getFileName().toString();
        if (!name.matches(".*\\.(java|json|ya?ml|gradle|properties|toml|md|mcmeta|txt)$")) return null;
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
