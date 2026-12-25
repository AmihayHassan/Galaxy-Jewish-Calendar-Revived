package com.galaxyjewishcalendar.revived;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.Test;

/** Text sizes come from ui/Type.java: a number written into a text-size call brings back the dozen sizes the scale replaced. */
public class TypeScaleTest {
    // setTextSize(15), Widgets.text(c, 15, ...), text(c, two ? 17 : 16, ...) and cell(..., 13, ...); the month cell (CellView) sizes its text by tier on purpose
    private static final Pattern LITERAL = Pattern.compile("setTextSize\\(\\s*[0-9]|(?:\\bWidgets\\.|(?<![.\\w]))(?:text|cell)\\([^,()]+,\\s*(?:\\w+\\s*\\?\\s*)?[0-9]");

    @Test public void noTextSizeIsANumberWrittenInTheCode() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Paths.get("src/main"))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java") && !f.endsWith("CellView.java"))::iterator) {
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) if (LITERAL.matcher(lines.get(i)).find()) found.add(p.getFileName() + ":" + (i + 1) + " " + lines.get(i).trim());
            }
        }
        assertTrue("use a Type constant:\n" + String.join("\n", found), found.isEmpty());
    }
}
