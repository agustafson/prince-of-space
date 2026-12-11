package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CaseLabelLayoutReproducerTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .indentSize(2)
            .lineLength(100)
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest(name = "{0} case {1}, singlePass={2}")
    @MethodSource("labels")
    void fittingTrailingCommentStaysBesideItsCaseLabel(String type, String label, boolean singlePass) {
        String input = """
                class T {
                  enum Mode { ON, OFF }
                  int read(TYPE tag) {
                    switch (tag) {
                      case LABEL: // label documentation
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """.replace("TYPE", type).replace("LABEL", label);
        String expected = """
                class T {
                  enum Mode {
                    ON,
                    OFF
                  }

                  int read(TYPE tag) {
                    switch (tag) {
                      case LABEL: // label documentation
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """.replace("TYPE", type).replace("LABEL", label);

        assertFormatting(input, expected, singlePass);
    }

    private static Stream<Arguments> labels() {
        return Stream.of(
                Arguments.of("int", "1", true),
                Arguments.of("int", "1", false),
                Arguments.of("char", "'A'", true),
                Arguments.of("char", "'A'", false),
                Arguments.of("String", "\"ready\"", true),
                Arguments.of("String", "\"ready\"", false),
                Arguments.of("Mode", "ON", true),
                Arguments.of("Mode", "ON", false));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void commentEndingAtTheLineLimitStaysBesideItsCaseLabel(boolean singlePass) {
        String comment = "// " + "x".repeat(100 - "      case 1: // ".length());
        assertThat("      case 1: " + comment).hasSize(100);

        String input = """
                class T {
                  int read(int tag) {
                    switch (tag) {
                      case 1: COMMENT
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """.replace("COMMENT", comment);
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void commentPastTheLineLimitLeadsAnIntactCaseLabel(boolean singlePass) {
        String comment = "// " + "x".repeat(101 - "      case 1: // ".length());
        assertThat("      case 1: " + comment).hasSize(101);

        String input = """
                class T {
                  int read(int tag) {
                    switch (tag) {
                      case 1: COMMENT
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """.replace("COMMENT", comment);
        String expected = """
                class T {
                  int read(int tag) {
                    switch (tag) {
                      COMMENT
                      case 1:
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """.replace("COMMENT", comment);

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void emptyFallThroughCasesKeepTheirFittingTrailingComments(boolean singlePass) {
        String input = """
                class T {
                  int skip(int tag, int currentOffset) {
                    switch (tag) {
                      case 3: // CONSTANT_Integer
                      case 4: // CONSTANT_Float
                      case 9: // CONSTANT_Fieldref
                      case 10: // CONSTANT_Methodref
                      case 11: // CONSTANT_InterfaceMethodref
                      case 12: // CONSTANT_NameAndType
                      case 17: // CONSTANT_Dynamic
                      case 18: // CONSTANT_InvokeDynamic
                        currentOffset += 5;
                        break;
                    }
                    return currentOffset;
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aLeadingCommentCanRemainAboveItsCaseLabel(boolean singlePass) {
        String input = """
                class T {
                  int read(int tag) {
                    switch (tag) {
                      // label documentation
                      case 1:
                        return 1;
                      default:
                        return 0;
                    }
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void switchExpressionKeepsCommentsAfterGroupedAndDefaultLabels(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    return switch (value) {
                      case 1, 2: // known values
                        yield 1;
                      default: // fallback
                        yield 0;
                    };
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void fittingMixedSuffixStaysAfterTheColon(boolean singlePass) {
        String input = """
                class T {
                  void read(int tag) {
                    switch (tag) {
                      case 1: /* encoding */ // UTF-8
                        break;
                    }
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void longSuffixStaysAfterAnEarlierCommentInTheLabel(boolean singlePass) {
        String input = """
                class T {
                  void read(int tag) {
                    switch (tag) {
                      case 1 /* encoding */: // MARKER
                        break;
                      default /* fallback */: // MARKER
                        break;
                    }
                  }
                }
                """.replace("MARKER", "x".repeat(80));
        assertFormatting(input, input, singlePass);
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
