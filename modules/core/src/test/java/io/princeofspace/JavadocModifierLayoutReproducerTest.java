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
    void fieldJavadocStaysBeforeTheFieldTypeAndName(boolean singlePass) {
        String input = """
                class T {
                  @Deprecated
                  /** Counts work. */
                  public int count;
                }
                """;
        String expected = """
                class T {
                  @Deprecated
                  /**
                   * Counts work.
                   */
                  public int count;
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void packageJavadocStaysBeforeThePackageKeyword(boolean singlePass) {
        String input = """
                @Deprecated
                /** Documents the package. */
                package example.work;
                """;
        String expected = """
                @Deprecated
                /**
                 * Documents the package.
                 */
                package example.work;
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void moduleJavadocStaysBeforeTheModuleKeyword(boolean singlePass) {
        String input = """
                @Deprecated
                /** Documents the module. */
                module example.work {}
                """;
        String expected = """
                @Deprecated
                /**
                 * Documents the module.
                 */
                module example.work {
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void javadocAfterAnInlineReturnAnnotationKeepsItsLayout(boolean singlePass) {
        String input = """
                class T {
                  public @Nullable /** Documents the return type. */ String run() { return ""; }
                }
                """;
        String expected = """
                class T {
                  public @Nullable /**
                   * Documents the return type.
                   */
                  String run() {
                    return "";
                  }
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
