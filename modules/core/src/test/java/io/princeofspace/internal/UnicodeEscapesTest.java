package io.princeofspace.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tabletest.junit.TableTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnicodeEscapesTest {

    @TableTest("""
            Scenario                               | Source                    | Expected
            Ordinary escape                        | before\\u0041after        | beforeAafter
            Repeated u                             | \\uuuu0041                | A
            Mixed-case hex                         | \\u00aF                   | \u00AF
            Even raw run                           | \\\\u006e                 | \\\\u006e
            Odd raw run                            | \\\\\\u006e               | \\\\n
            Escaped backslash                      | \\u005C\\u006e            | \\n
            Escaped then two raw backslashes       | \\u005C\\\\u006e          | \\\\n
            Escaped then three raw backslashes     | \\u005C\\\\\\u006e        | \\\\\\\\u006e
            Escaped then four raw backslashes      | \\u005C\\\\\\\\u006e      | \\\\\\\\n
            Two escaped then two raw backslashes   | \\u005C\\u005C\\\\u006e   | \\\\\\\\u006e
            Two escaped then three raw backslashes | \\u005C\\u005C\\\\\\u006e | \\\\\\\\n
            Produced backslash is not rescanned    | \\u005Cu0041              | \\u0041
            Produced u is not rescanned            | \\\\\\u00750041           | \\\\u0041
            Surrogate pair                         | \\uD83D\\uDE00            | 😀
            Trailing backslash                     | \\u0041\\                 | A\\
            """)
    void followsJlsEligibility(String source, String expected) throws Exception {
        assertThat(UnicodeEscapes.decode(source).source()).isEqualTo(expected);
    }

    @Test
    void translatesLogicalLineEndings() throws Exception {
        assertThat(UnicodeEscapes.decode("a\\u000Db\\u000Ac").source()).isEqualTo("a\rb\nc");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "class T {}", "\\", "\\\\u0041", "\\\\uZZZZ"})
    void retainsSourceWhenNoEscapeIsEligible(String source) throws Exception {
        assertThat(UnicodeEscapes.decode(source).source()).isSameAs(source);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\u", "\\uuuu", "\\u0", "\\u00", "\\u000", "\\u000g", "\\u-001", "\\u００４１"})
    void rejectsMalformedEligibleEscapes(String source) {
        assertThatThrownBy(() -> UnicodeEscapes.decode("abc" + source))
                .isInstanceOf(UnicodeEscapes.InvalidEscapeException.class)
                .hasMessage("Invalid Unicode escape at source offset 3");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\uD800\\\\u000A", "\\uD800\\\\\\u000A", "\\uD800\\u005C\\\\u006e", "\uD800" + "\\\\u006e"})
    void rejectsUnicodeEscapesAfterSurrogateBackslashRuns(String source) {
        assertThatThrownBy(() -> UnicodeEscapes.decode(source))
                .isInstanceOf(UnicodeEscapes.InvalidEscapeException.class)
                .hasMessage("Compiler-dependent Unicode escape after isolated high surrogate at source offset "
                        + source.lastIndexOf("\\u"));
    }

    @Test
    void consumesExactlyFourHexDigits() throws Exception {
        assertThat(UnicodeEscapes.decode("\\u00412").source()).isEqualTo("A2");
    }
}
