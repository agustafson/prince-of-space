package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class JavadocModifierLayoutReproducerTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .indentSize(2)
            .lineLength(100)
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void methodJavadocBetweenAnnotationAndModifiersStaysBeforeModifiers(boolean singlePass) {
        String input = """
                class T {
                  @Deprecated
                  /** Runs work. */
                  public static void run() {}
                }
                """;
        String expected = """
                class T {
                  @Deprecated
                  /**
                   * Runs work.
                   */
                  public static void run() {}
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void overrideJavadocStaysBeforeThePublicModifier(boolean singlePass) {
        String input = """
                class T {
                  @Override
                  /** Runs work. */
                  public String toString() { return "T"; }
                }
                """;
        String expected = """
                class T {
                  @Override
                  /**
                   * Runs work.
                   */
                  public String toString() {
                    return "T";
                  }
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void classJavadocStaysBeforeTheClassModifiers(boolean singlePass) {
        String input = """
                @Deprecated
                /** Runs work. */
                public class T {}
                """;
        String expected = """
                @Deprecated
                /**
                 * Runs work.
                 */
                public class T {
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void javadocOnTheAnnotationLineStartsItsOwnLine(boolean singlePass) {
        String input = """
                class T {
                  @Deprecated /* explanation */ /** Runs work. */ public static void run() {}
                }
                """;
        String expected = """
                class T {
                  @Deprecated /* explanation */
                  /**
                   * Runs work.
                   */
                  public static void run() {}
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void javadocBeforeAnAnnotationRemainsSupported(boolean singlePass) {
        String input = """
                class T {
                  /** Runs work. */
                  @Deprecated
                  public static void run() {}
                }
                """;
        String expected = """
                class T {
                  /**
                   * Runs work.
                   */
                  @Deprecated
                  public static void run() {}
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    private static void assertFormatting(String input, String expected, boolean singlePass) {
        Formatter formatter = new Formatter(CONFIG, singlePass);

        assertThat(formatter.format(input))
                .as("Complete formatted source, singlePass=%s", singlePass)
                .isEqualTo(expected);
        if (!singlePass) {
            assertThat(formatter.format(expected)).as("Converged output remains unchanged").isEqualTo(expected);
        }
    }
}
