package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Tag;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compares {@link Formatter#format(String)} on each {@code examples/inputs/.../FormatterShowcase.java}
 * against golden files under {@code examples/outputs/}. Prefer fixing the formatter to match; after
 * agreed behavior changes, regenerate with {@code RegenerateShowroomGoldens} (see {@code REGENERATE_SHOWROOM}).
 *
 * <p>Showroom goldens also run under the default {@code ./gradlew :core:test} task. To run only this
 * suite: {@code ./gradlew :core:showroomGoldenTest}.
 */
@Tag("showroom-golden")
@SuppressWarnings("PMD.AvoidLiteralsInIfCondition")
public class FormatterShowcaseGoldenTest {

    static Path repoRoot() {
        return RepoPaths.repoRoot();
    }

    /**
     * Maps matrix filename segments to {@link FormatterConfig}.
     */
    static FormatterConfig formatterConfigFor(JavaLanguageLevel level, String goldenFileName) {
        String base = goldenFileName.replace(".java", "");
        String[] p = base.split("-", 3);
        if (p.length != 3) {
            throw new IllegalArgumentException("Unexpected golden name: " + goldenFileName);
        }
        WrapStyle wrap = WrapStyle.valueOf(p[0].toUpperCase(Locale.ROOT));
        if (!"closingparen".equals(p[1])) {
            throw new IllegalArgumentException("Expected closingparen segment: " + goldenFileName);
        }
        boolean closing = Boolean.parseBoolean(p[2]);
        return FormatterConfig.builder()
                .wrapStyle(wrap)
                .closingParenOnNewLine(closing)
                .javaLanguageLevel(level)
                .build();
    }

    static String showcaseDirFor(JavaLanguageLevel level) {
        return switch (level.level()) {
            case 8 -> "java8";
            case 17 -> "java17";
            case 21 -> "java21";
            case 25 -> "java25";
            default -> throw new IllegalArgumentException("Unsupported showcase language level: " + level);
        };
    }

    private static String nl(String s) {
        return s.replace("\r\n", "\n");
    }

    @TypeConverter
    public static JavaLanguageLevel languageLevel(int release) {
        return JavaLanguageLevel.of(release);
    }

    @TableTest("""
            Java level      | Golden file
            {8, 17, 21, 25} | {balanced-closingparen-false.java, balanced-closingparen-true.java}
            {8, 17, 21, 25} | {narrow-closingparen-false.java, narrow-closingparen-true.java}
            {8, 17, 21, 25} | {wide-closingparen-false.java, wide-closingparen-true.java}
            """)
    void matchesGolden(JavaLanguageLevel level, String goldenName) throws IOException {
        Path examples = RepoPaths.examplesRoot();
        String dir = showcaseDirFor(level);
        Path input = examples.resolve("inputs").resolve(dir).resolve("FormatterShowcase.java");
        Path goldenPath = examples.resolve("outputs").resolve(dir).resolve(goldenName);

        String source = Files.readString(input, StandardCharsets.UTF_8);
        String expected = Files.readString(goldenPath, StandardCharsets.UTF_8);
        Formatter f = new Formatter(formatterConfigFor(level, goldenName));
        assertThat(nl(f.format(source))).isEqualTo(nl(expected));
    }
}
