package com.galaxyjewishcalendar.revived;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.Test;

/** Neither the compiler nor Android lint says so when an import is no longer used: this does. */
public class UnusedImportsTest {
    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?[\\w.]+\\.(\\w+)\\s*;\\s*$");

    @Test public void noSourceFileImportsWhatItDoesNotUse() throws IOException {
        List<String> unused = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Paths.get("src"))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                StringBuilder body = new StringBuilder();
                for (String l : lines) if (!l.trim().startsWith("import ")) body.append(l).append('\n');
                for (String l : lines) {
                    Matcher m = IMPORT.matcher(l);
                    if (m.matches() && !Pattern.compile("\\b" + m.group(1) + "\\b").matcher(body).find()) unused.add(p + ": " + l.trim());
                }
            }
        }
        assertTrue("unused imports:\n" + String.join("\n", unused), unused.isEmpty());
    }
}
