package io.princeofspace;

import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("PMD.AvoidDuplicateLiterals")
class ScriptFormattingTest {

    private static final String SHEBANG = "#!/usr/bin/env -S java --source 25";
    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void preservesShebangAndFormatsJavaBody(boolean fastSinglePass) {
        Formatter formatter = new Formatter(CONFIG, fastSinglePass);
        String input = SHEBANG + "\nclass Hello {int answer(){return 42;}}\n";
        String expected = SHEBANG + "\n" + """
                class Hello {
                    int answer() {
                        return 42;
                    }
                }
                """;

        String output = formatter.format(input);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r", "\n\n", "\n\n\n"})
    void normalisesWhitespaceAfterShebang(String lineEnding) {
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(SHEBANG + lineEnding + "class Hello {}" + lineEnding);

        assertThat(output).isEqualTo(SHEBANG + "\nclass Hello {\n}\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @ValueSource(strings = {SHEBANG, SHEBANG + "\n", SHEBANG + "\r\n"})
    void preservesShebangWithoutJavaBody(String input) {
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(input);

        assertThat(output).isEqualTo(SHEBANG + "\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\u000a", "\\uZZZZ"})
    void preservesUnicodeEscapeTextInShebang(String unicodeText) {
        String shebang = SHEBANG + " -Dname=" + unicodeText;
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(shebang + "\nclass Hello {}\n");

        assertThat(output).isEqualTo(shebang + "\nclass Hello {\n}\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @Test
    void decodesUnicodeEscapesInJavaBody() {
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(SHEBANG + "\nclass Hello {String name = \"\\u0041\";}\n");

        assertThat(output).isEqualTo(SHEBANG + "\nclass Hello {\n    String name = \"A\";\n}\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void unicodeFailuresKeepOriginalSourceOffset(String lineEnding) {
        String header = SHEBANG + " -Dname=\\uZZZZ😀";
        for (String body : new String[] {
                "class Hello {} // \\uZZZZ",
                "class Hello {} // \\u005C\\\\u000A",
                "class Hello {String name = \"\\uD800\\\\u006e\";}"
        }) {
            String input = header + lineEnding + body;
            for (boolean fastSinglePass : new boolean[] {false, true}) {
                FormatResult result = new Formatter(CONFIG, fastSinglePass).formatResult(input);
                assertThat(result).isInstanceOfSatisfying(FormatResult.ParseFailure.class, failure ->
                        assertThat(failure.message()).contains("source offset " + input.lastIndexOf("\\u")));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void unicodeParseFailureKeepsOriginalLineNumber(String lineEnding) {
        String input = SHEBANG + lineEnding + "class Hello {String name = \"\\u0041\";}\n#\n";

        assertThat(new Formatter(CONFIG).formatResult(input))
                .isInstanceOfSatisfying(FormatResult.ParseFailure.class, failure ->
                        assertThat(failure.message()).contains("line 3,"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void parseFailureKeepsOriginalLineNumber(String lineEnding) {
        FormatResult result = new Formatter(CONFIG).formatResult(SHEBANG + lineEnding + "#");

        assertThat(result).isInstanceOfSatisfying(FormatResult.ParseFailure.class, failure ->
                assertThat(failure.message()).contains("line 2,"));
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "\n", "\uFEFF"})
    void rejectsShebangAfterOtherCharacters(String prefix) {
        assertThat(new Formatter(CONFIG).formatResult(prefix + SHEBANG + "\nclass Hello {}\n"))
                .isInstanceOf(FormatResult.ParseFailure.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "///usr/bin/env jbang \"$0\" \"$@\" ; exit $?",
        "///usr/bin/env jbang --java 25 --deps com.example.group:example-long-artifact-name:1.0.0 --fresh \"$0\" \"$@\" ; exit $?"
    })
    void preservesJbangLauncherAndDirectives(String launcher) {
        String directives = "\n//JAVA 25\n//DEPS org.slf4j:slf4j-api:2.0.20\n//RUNTIME_OPTIONS -Xmx64m\n";
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(launcher + directives + "class Hello {}\n");

        assertThat(output).isEqualTo(launcher + directives + "class Hello {\n}\n");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @Test
    void preservesMarkdownJavadoc() {
        String input = """
                /// A **bold** link to [String].
                ///
                /// - first
                /// - second
                ///
                /// ```java
                /// int x = 1;
                /// ```
                class Hello {int answer(){return 42;}}
                """;
        String expected = """
                /// A **bold** link to [String].
                ///
                /// - first
                /// - second
                ///
                /// ```java
                /// int x = 1;
                /// ```
                class Hello {
                    int answer() {
                        return 42;
                    }
                }
                """;
        Formatter formatter = new Formatter(CONFIG);

        String output = formatter.format(input);

        assertThat(output).isEqualTo(expected);
        assertThat(formatter.format(output)).isEqualTo(output);
    }
}
