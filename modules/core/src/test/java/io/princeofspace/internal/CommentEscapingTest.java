package io.princeofspace.internal;

import com.github.javaparser.Providers;
import com.github.javaparser.UnicodeEscapeProcessingProvider;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tabletest.junit.TableTest;

import java.io.IOException;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommentEscapingTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void protectsEveryBackslashBeforeUnicodeLookingText(int backslashes) {
        String content = "\\".repeat(backslashes) + "u002A/";
        assertThat(CommentUtils.escapeCommentContent(content)).isEqualTo("\\u005C".repeat(backslashes) + "u002A/");
    }

    @TableTest("""
            Scenario                        | Backslashes        | Suffix
            Unicode-like text               | {0, 1, 2, 3, 4, 5} | {uXXXX, uDC01, u000a, u002a/, u002f, uuuuXXXX}
            Raw high surrogate              | {0, 1, 2, 3, 4, 5} | \uD801
            Raw low surrogate               | {0, 1, 2, 3, 4, 5} | \uDC01
            Raw surrogate pair              | {0, 1, 2, 3, 4, 5} | \uD801\uDC01
            NUL                             | {0, 1, 2, 3, 4, 5} | '\0'
            Plain text                      | {0, 1, 2, 3, 4, 5} | path
            Empty suffix                    | {0, 1, 2, 3, 4, 5} | ''
            Raw low before escaped high     | 0                  | \uDC01\\uD801
            """)
    void encodedContentRetainsDecodedCharactersAndConverges(int backslashes, String suffix)
            throws IOException, UnicodeEscapes.InvalidEscapeException {
        String decoded = "\\".repeat(backslashes) + suffix;
        String escaped = CommentUtils.escapeCommentContent(decoded);

        assertThat(StandardCharsets.UTF_8.newEncoder().canEncode(CharBuffer.wrap(escaped))).isTrue();
        assertThat(escaped).doesNotContain("\0");
        assertThat(decode(escaped)).isEqualTo(decoded);
        assertThat(UnicodeEscapes.decode(escaped).source()).isEqualTo(decoded);
        assertThat(UnicodeEscapes.decode(escaped).ambiguities()).isEmpty();
        assertThat(CommentUtils.escapeCommentContent(decode(escaped))).isEqualTo(escaped);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\uDC01", "\\uXXXX\uDC01"})
    void retainsCommentTextThatTheSurrogateGuardRejects(String suffix) throws IOException {
        String decoded = Character.toString(0xD801) + suffix;
        String escaped = CommentUtils.escapeCommentContent(decoded);
        assertThat(decode(escaped)).isEqualTo(decoded);
        assertThatThrownBy(() -> UnicodeEscapes.decode(escaped))
                .isInstanceOf(UnicodeEscapes.InvalidEscapeException.class)
                .hasMessage("Compiler-dependent Unicode escape after isolated high surrogate at source offset 6");
    }

    private static String decode(String source) throws IOException {
        StringBuilder decoded = new StringBuilder();
        try (var provider = new UnicodeEscapeProcessingProvider(Providers.provider(source))) {
            char[] buffer = new char[32];
            for (int count = provider.read(buffer, 0, buffer.length);
                    count != -1;
                    count = provider.read(buffer, 0, buffer.length)) {
                decoded.append(buffer, 0, count);
            }
        }
        return decoded.toString();
    }
}
