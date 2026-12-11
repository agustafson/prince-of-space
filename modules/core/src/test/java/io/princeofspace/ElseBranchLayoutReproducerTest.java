package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ElseBranchLayoutReproducerTest {

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .indentSize(2)
            .lineLength(100)
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void commentBeforeElseIfDoesNotSplitItsHeader(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    }
                    // alternate branch
                    else if (value == 1) {
                      return 1;
                    } else {
                      return 2;
                    }
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void trailingBraceCommentDoesNotSplitTheElseHeader(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } // alternate branch
                    else {
                      return 1;
                    }
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void commentAfterElseLeadsTheCompleteElseIfHeader(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } else
                    // alternate branch
                    if (value == 1) {
                      return 1;
                    } else {
                      return 2;
                    }
                  }
                }
                """;
        String expected = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    }
                    // alternate branch
                    else if (value == 1) {
                      return 1;
                    } else {
                      return 2;
                    }
                  }
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void commentInsideTheElseIfBodyKeepsTheHeaderTogether(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } else if (value == 1) {
                      // alternate branch
                      return 1;
                    } else {
                      return 2;
                    }
                  }
                }
                """;
        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void keepsAdjacentBranchLabelsInOrderWhenAddingBraces(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } // first branch
                    // second branch
                    else if (value == 1) {
                      return 1;
                    } else /* inline */ if (value == 2) {
                      return 2;
                    } else // last branch
                      return 3;
                  }
                }
                """;
        String expected = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } // first branch
                    // second branch
                    else if (value == 1) {
                      return 1;
                    } else /* inline */ if (value == 2) {
                      return 2;
                    }
                    // last branch
                    else {
                      return 3;
                    }
                  }
                }
                """;

        assertFormatting(input, expected, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void keepsMarkdownAndInlineBlockCommentsInSourceOrder(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } /// first branch
                    else /* fallback */ {
                      return 1;
                    }
                  }
                }
                """;

        assertFormatting(input, input, singlePass);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void keepsInlineBlockCommentAfterElse(boolean singlePass) {
        String input = """
                class T {
                  int read(int value) {
                    if (value == 0) {
                      return 0;
                    } else /* fallback */
                    if (value == 1) {
                      return 1;
                    } else {
                      return 2;
                    }
                  }
                }
                """;
        String expected = input.replace("else /* fallback */\n    if", "else /* fallback */ if");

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
