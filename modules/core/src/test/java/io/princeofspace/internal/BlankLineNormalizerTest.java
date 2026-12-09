package io.princeofspace.internal;

import io.princeofspace.Formatter;
import io.princeofspace.model.FormatterConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@SuppressWarnings("PMD.AvoidDuplicateLiterals")
class BlankLineNormalizerTest {

    @Test
    void blankAfterOpenBrace_removed() {
        assertThat(BlankLineNormalizer.normalize("{\n\n    foo();\n}"))
                .isEqualTo("{\n    foo();\n}");
    }

    @Test
    void blankBeforeCloseBrace_removed() {
        assertThat(BlankLineNormalizer.normalize("{\n    foo();\n\n}"))
                .isEqualTo("{\n    foo();\n}");
    }

    @Test
    void consecutiveBlanks_collapsedToOne() {
        assertThat(BlankLineNormalizer.normalize("a\n\n\nb"))
                .isEqualTo("a\n\nb");
    }

    @Test
    void threeBlanks_collapsedToOne() {
        assertThat(BlankLineNormalizer.normalize("a\n\n\n\nb"))
                .isEqualTo("a\n\nb");
    }

    @Test
    void singleBlankBetweenStatements_preserved() {
        assertThat(BlankLineNormalizer.normalize("a\n\nb"))
                .isEqualTo("a\n\nb");
    }

    @Test
    void blankAtStartOfBlock_andEndOfBlock_bothRemoved() {
        String input = "void m() {\n\n    a();\n    b();\n\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("void m() {\n    a();\n    b();\n}");
    }

    @Test
    void blankBetweenMethodsInBlock_preserved() {
        String input = "class T {\n    void a() {}\n\n    void b() {}\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\n    void a() {}\n\n    void b() {}\n}");
    }

    @Test
    void class_noBlankLineAfterOpeningBrace() {
        String input = "class T {\n\n    void a() {}\n}";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo("class T {\n    void a() {}\n}");
    }

    @Test
    void interface_noBlankLineAfterOpeningBrace() {
        String input = "interface I {\n\n    void run();\n}";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo("interface I {\n    void run();\n}");
    }

    @Test
    void enum_noBlankLineAfterOpeningBrace() {
        String input = "enum E {\n\n    A\n}";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo("enum E {\n    A\n}");
    }

    @Test
    void nestedInterface_noBlankLineAfterOpeningBrace() {
        String input = "class Outer {\n    interface Inner {\n\n        void run();\n    }\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class Outer {\n    interface Inner {\n        void run();\n    }\n}");
    }

    @Test
    void sourceWithNoBlankLines_unchanged() {
        String input = "class T {\n    void m() {\n        return;\n    }\n}";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo(input);
    }

    @Test
    void emptyString_unchanged() {
        assertThat(BlankLineNormalizer.normalize("")).isEqualTo("");
    }

    @Test
    void blankBeforeElse_removed() {
        // "}" starts the else line — treated as close-brace context
        String input = "if (x) {\n    a();\n\n} else {\n    b();\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("if (x) {\n    a();\n} else {\n    b();\n}");
    }

    @Test
    void blankAfterOpenBrace_andBeforeCloseBrace_bothRemoved() {
        String input = "{\n\n    x();\n\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("{\n    x();\n}");
    }

    @Test
    void blankLineBetweenImports_preserved() {
        String input =
                """
                import java.util.List;

                import java.util.Map;

                class T {}
                """;
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo(input);
    }

    @Test
    void blankLineBetweenImports_preservedWhenWhitespaceAfterImportKeywordIsTab() {
        String input = "import\tjava.util.List;\n\nimport\tjava.util.Map;\n\nclass T {}\n";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo(input);
    }

    @Test
    void textBlockBlanks_preservedWhileStructuralBlanksAreRemoved() {
        String literal = "\"\"\"\n{\n\n}\na\n\n\nb\n\"\"\"";
        String input = "class T {\n\nString s = " + literal + ";\n\n\nvoid m() {\n\n}\n\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\nString s = " + literal + ";\n\nvoid m() {\n}\n}");
    }

    @Test
    void tokenOffsets_accountForCommentsTabsCrLfGenericsAndShifts() {
        String literal = "\"\"\"\r\n\t{\r\n\r\n\t}\r\n\r\n\r\n\t\"\"\"";
        String prefix = "\t/* \"\"\"\r\n comment */\r\nclass T {\r\n";
        String declarations = "java.util.List<java.util.List<java.util.List<java.util.List<String>>>> a;\r\n"
                + "int b = 32 >>> 2; { b >>= 1; b >>>= 1; }\f\r\n";
        String values = "String s = " + literal + " + " + literal + ";\r\n";
        String suffix = "} // trailing EOF";
        String input = prefix + "\r\n" + declarations + "\r\n\r\n" + values + "\r\n\r\n" + suffix;
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo(prefix + declarations + "\r\n" + values + suffix);
    }

    @Test
    void quoteSequencesInCommentsAndStrings_doNotProtectStructuralBlanks() {
        String input = "class T {\n/* \"\"\" */\n\n\nString s = \"\\\"\\\"\\\"\";\n\n\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\n/* \"\"\" */\n\nString s = \"\\\"\\\"\\\"\";\n}");
    }

    @Test
    void modernSyntaxAndEscapedDelimiters_keepLiteralBoundaries() {
        String input = "/// \"\"\" in markdown\nrecord R(String s) {\n"
                + "String f(Object o) { return switch (o) {\n"
                + "case String x when !x.isEmpty() -> \"\"\"\n\\\"\"\"\n\n\nend\n\"\"\";\n"
                + "default -> \"\\u0000\";\n}; }\n}\n";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo(input);
    }

    @Test
    void blockCommentBlanks_followTheBlankLineRules() {
        String comment = "/* {\n\n}\na\n\n\nb\n*/";
        String input = "class T {\n\n" + comment + "\n\n\nvoid m() {\n\n}\n\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\n/* {\n}\na\n\nb\n*/\n\nvoid m() {\n}\n}");
    }

    @Test
    void javadocBlanks_normalisedAtEndOfSource() {
        String comment = "/**\nparagraph\n\n\nnext paragraph\n*/";
        assertThat(BlankLineNormalizer.normalize("class T {}\n\n\n" + comment))
                .isEqualTo("class T {}\n\n/**\nparagraph\n\nnext paragraph\n*/");
    }

    @Test
    void carriageReturns_preserveLiteralBlanksAndNormaliseStructuralBlanks() {
        String literal = "\"\"\"\r{\r\r}\ra\r\r\rb\r\"\"\"";
        String input = "class T {\r\rString s = " + literal + ";\r\r\rvoid m() {\r\r}\r\r}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\rString s = " + literal + ";\r\rvoid m() {\r}\r}");
    }

    @Test
    void blockCommentBlanks_normalisedDuringFormattingAndConvergence() {
        String comment = "/* {\n\n}\na\n\n\nb\n*/";
        String input = "class T { void m() { use(1 " + comment + "); } }";
        String expected = "/* {\n}\na\n\nb\n*/";
        assertThat(new Formatter(FormatterConfig.defaults(), true).format(input)).contains(expected);
        Formatter formatter = new Formatter(FormatterConfig.defaults());
        String formatted = formatter.format(input);
        assertThat(formatted).contains(expected);
        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"/* */\"", "\"/*\"", "\"*/\""})
    void commentBlanks_normalisedAfterQuotedMarkers(String marker) {
        String comment = "/* first\n\n\nsecond */";
        String declaration = "String marker = " + marker + ";\n";
        String input = "class T {\n" + declaration + "\n\n" + comment + "\n\n\nvoid m() {}\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\n" + declaration + "\n/* first\n\nsecond */\n\nvoid m() {}\n}");
    }

    @Test
    void commentBlanks_normalisedWhenTheOpenerOverlapsAQuotedMarkersCloser() {
        String comment = "/*/ first\n\n\nsecond */";
        String input = "class T {\nString marker = \"/*\";\n" + comment + "\n}";
        assertThat(BlankLineNormalizer.normalize(input))
                .isEqualTo("class T {\nString marker = \"/*\";\n/*/ first\n\nsecond */\n}");
    }

    @Test
    void asteriskOnlyCommentLines_preservedDuringFormattingAndConvergence() {
        String comment = "/*\n *\n * foo\n *\n *\n */";
        String input = comment + "\nclass T {}";
        assertThat(BlankLineNormalizer.normalize(input)).isEqualTo(input);
        assertThat(new Formatter(FormatterConfig.defaults(), true).format(input)).startsWith(comment);
        Formatter formatter = new Formatter(FormatterConfig.defaults());
        String formatted = formatter.format(input);
        assertThat(formatted).startsWith(comment);
        assertThat(formatter.format(formatted)).isEqualTo(formatted);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void textBlockBlanks_preservedWhileCommentBlanksAreNormalised(String separator) {
        String literal = "\"\"\"\n{\n\n}\na\n\n\nb\n\"\"\"";
        String input = "class T {\n/* first\n \n\t\nsecond */\nString s = " + literal + ";\n}";
        String expected = "class T {\n/* first\n \nsecond */\nString s = " + literal + ";\n}";
        assertThat(BlankLineNormalizer.normalize(input.replace("\n", separator)))
                .isEqualTo(expected.replace("\n", separator));
    }
}
