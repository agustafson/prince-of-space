package io.princeofspace;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.CharLiteralExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.TextBlockLiteralExpr;
import io.princeofspace.model.FormatResult;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tabletest.junit.TableTest;

import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;

class SurrogateCharLiteralReproducerTest {

    private static final String PARAMETER_CASE_NAME = "[{index}]";
    private static final String WORD_PREFIX = "word ";
    private static final String ESCAPE_SPELLING = "\\u001B";
    private static final String ASCII_ESCAPE_WIDTH = "ZZZZZZ";
    private static final String CONCAT_SEPARATOR = " + ";
    private static final String STRING_FIELD_END = "\"; }";

    private static final FormatterConfig CONFIG = FormatterConfig.builder()
            .indentSize(2)
            .lineLength(60)
            .javaLanguageLevel(JavaLanguageLevel.of(25))
            .build();

    @ParameterizedTest(name = PARAMETER_CASE_NAME)
    @MethodSource("charSpellings")
    void charValuesSurviveUtf8Encoding(String spelling, int expected)
            throws CharacterCodingException {
        for (String keyword : List.of("class", "cl\\u0061ss")) {
            String input = keyword + " T { char value = '" + spelling + "'; }";
            for (boolean singlePass : new boolean[] {false, true}) {
                Formatter formatter = new Formatter(CONFIG, singlePass);
                String output = formatter.format(input);
                String persisted = encodeAsUtf8(output);

                assertThat(parseSaved(persisted).findAll(CharLiteralExpr.class))
                        .extracting(literal -> (int) literal.asChar())
                        .containsExactly(expected);
                if (expected == 'é' || expected == '中') {
                    assertThat(output).contains("'" + (char) expected + "'");
                }
                if (!singlePass) {
                    assertThat(formatter.format(output)).isEqualTo(output);
                }
            }
        }
    }

    static Stream<Arguments> charSpellings() {
        List<Arguments> cases = new ArrayList<>();
        for (char value : new char[] {'A', 'é', '中', '\u0301', '\uD7FF', '\uD800', '\uDBFF',
                '\uDC00', '\uDFFF', '\uE000', '\uFDD0', '\uFFFE', '\uFFFF', '\uFEFF', '\u200D', '\u202E'}) {
            cases.add(Arguments.of(String.valueOf(value), (int) value));
            cases.add(Arguments.of(unicodeEscapes(String.valueOf(value)), (int) value));
        }
        cases.addAll(List.of(
                Arguments.of("\\n", 10), Arguments.of("\\r", 13), Arguments.of("\\t", 9),
                Arguments.of("\\b", 8), Arguments.of("\\f", 12), Arguments.of("\\'", 39),
                Arguments.of("\\\"", 34), Arguments.of("\\\\", 92), Arguments.of("\\0", 0),
                Arguments.of("\\141", 97), Arguments.of("\\377", 255),
                Arguments.of("\\uuuu0041", 65), Arguments.of("\\u005c\\u005c", 92)));
        return cases.stream();
    }

    @ParameterizedTest(name = PARAMETER_CASE_NAME)
    @MethodSource("stringSpellings")
    void shortAndWrappedStringValuesSurviveUtf8Encoding(String spelling, String value)
            throws CharacterCodingException {
        for (int repeats : new int[] {1, 30}) {
            boolean wrapped = repeats > 1;
            for (String keyword : List.of("class", "cl\\u0061ss")) {
                String input = keyword + " T { String value = \"" + (WORD_PREFIX + spelling).repeat(repeats) + STRING_FIELD_END;
                String expected = (WORD_PREFIX + value).repeat(repeats);
                for (boolean singlePass : new boolean[] {false, true}) {
                    Formatter formatter = new Formatter(CONFIG, singlePass);
                    String output = formatter.format(input);
                    String persisted = encodeAsUtf8(output);

                    assertThat(parseSaved(persisted).findAll(StringLiteralExpr.class).stream()
                            .map(StringLiteralExpr::asString).collect(joining())).isEqualTo(expected);
                    if (wrapped) {
                        assertThat(output).contains("+ ");
                    }
                    assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(60));
                    for (String unicode : List.of("é", "中", "😀")) {
                        if (value.contains(unicode)) {
                            assertThat(output).contains(unicode);
                        }
                    }
                    if (!singlePass) {
                        assertThat(formatter.format(output)).isEqualTo(output);
                    }
                }
            }
        }
    }

    static Stream<Arguments> stringSpellings() {
        List<Arguments> cases = new ArrayList<>();
        String highStart = Character.toString(0xD800);
        String highEnd = Character.toString(0xDBFF);
        String lowStart = Character.toString(0xDC00);
        String lowEnd = Character.toString(0xDFFF);
        for (String value : List.of("Aé中\u0301", "\uD7FF\uE000\uFDD0\uFFFE\uFFFF", highStart, lowEnd,
                highStart + lowStart, highEnd + lowEnd, "😀", lowStart + highStart, highStart + highEnd,
                lowStart + lowEnd, highStart + "x" + lowStart, highStart + highStart + lowStart + lowStart)) {
            cases.add(Arguments.of(value, value));
            cases.add(Arguments.of(unicodeEscapes(value), value));
        }
        cases.add(Arguments.of("\\\"\\'\\\\\\n\\r\\t\\b\\f\\0\\141\\377", "\"'\\\n\r\t\b\f\0a\u00FF"));
        cases.add(Arguments.of("\\\\uD800", "\\uD800"));
        cases.add(Arguments.of("\\u005c\\u005c\\u005c\\u006e", "\\\n"));
        cases.add(Arguments.of(Character.toString(0xD83D) + "\\uDE00", "😀"));
        cases.add(Arguments.of("\\uD83D" + Character.toString(0xDE00), "😀"));
        return cases.stream();
    }

    @ParameterizedTest(name = PARAMETER_CASE_NAME)
    @ValueSource(strings = {"😀", "\\uD83D\\uDE00", "\\u000A", "\\u000D", "\\u0027"})
    void rejectsInvalidCharLiterals(String spelling) {
        String input = "class T { char value = '" + spelling + "'; }";
        assertThat(new Formatter(CONFIG).formatResult(input)).isInstanceOf(FormatResult.ParseFailure.class);
    }

    private static String unicodeEscapes(String value) {
        StringBuilder escaped = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            escaped.append("\\u").append(HexFormat.of().withUpperCase().toHexDigits(value.charAt(i)));
        }
        return escaped.toString();
    }

    private static String encodeAsUtf8(String output) throws CharacterCodingException {
        var encoded = StandardCharsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(output));
        String decoded = StandardCharsets.UTF_8.newDecoder().decode(encoded).toString();
        assertThat(decoded).isEqualTo(output);
        return decoded;
    }

    @Test
    void surrogateCharValuesSurviveSavingAsUtf8() throws CharacterCodingException {
        String input = "class Surrogates { char high = '\\uD801'; char low = '\\uDC01'; }";
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .indentSize(2)
                .lineLength(100)
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .build());

        String output = formatter.format(input);
        String persisted = encodeAsUtf8(output);

        assertThat(formatter.format(output)).isEqualTo(output);
        assertThat(parseSaved(persisted).findAll(CharLiteralExpr.class))
                .as("UTF-16 code units after a UTF-8 round trip")
                .extracting(literal -> (int) literal.asChar())
                .containsExactly(0xD801, 0xDC01);
    }

    @Test
    void escapedSurrogateWidthsAndCommentsArePreserved() throws CharacterCodingException {
        String input = "class Chars { void test() { consume('\\uD800', /* middle */ '\\uDC00', "
                + "'\\uDBFF', '\\uDFFF'); } }";
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(50).build());

        String output = formatter.format(input);

        assertThat(output).contains("/* middle */");
        assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(50));
        assertThat(formatter.format(output)).isEqualTo(output);
        String persisted = encodeAsUtf8(output);
        assertThat(parseSaved(persisted).findAll(CharLiteralExpr.class))
                .extracting(literal -> (int) literal.asChar())
                .containsExactly(0xD800, 0xDC00, 0xDBFF, 0xDFFF);
    }

    @Test
    void savedSourceOracleRejectsUnicodeEscapedDelimitersAndLineTerminators() {
        for (String source : List.of("class T { char c = '\\u000A'; }",
                "class T { char c = '\\u000D'; }", "class T { char c = '\\u0027'; }",
                "class T { String s = \"\\u0022\"; }")) {
            assertThat(savedSourceParser().parse(source).isSuccessful()).isFalse();
        }
    }

    @ParameterizedTest(name = PARAMETER_CASE_NAME)
    @MethodSource("controlCharacters")
    void controlValuesAreEscapedInCharsAndStrings(int codeUnit) throws CharacterCodingException {
        String value = Character.toString(codeUnit);
        for (String spelling : List.of(value, unicodeEscapes(value), "\\" + Integer.toOctalString(codeUnit))) {
            for (boolean singlePass : new boolean[] {false, true}) {
                Formatter formatter = new Formatter(CONFIG, singlePass);
                String input = "class T { char c = '" + spelling + "'; String s = \""
                        + (WORD_PREFIX + spelling).repeat(30) + STRING_FIELD_END;
                String output = formatter.format(input);
                String saved = encodeAsUtf8(output);
                assertThat(output).doesNotContain(value);
                CompilationUnit parsed = parseSaved(saved);
                assertThat(parsed.findFirst(CharLiteralExpr.class).orElseThrow().asChar()).isEqualTo((char) codeUnit);
                assertThat(parsed.findAll(StringLiteralExpr.class).stream().map(StringLiteralExpr::asString)
                        .collect(joining())).isEqualTo((WORD_PREFIX + value).repeat(30));
                assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(60));
                if (!singlePass) {
                    assertThat(formatter.format(output)).isEqualTo(output);
                }
            }
        }
    }

    static Stream<Integer> controlCharacters() {
        return Stream.concat(IntStream.rangeClosed(0, 31)
                .filter(value -> value != 10 && value != 13).boxed(), IntStream.rangeClosed(127, 159).boxed());
    }

    @Test
    void fittingOctalControlLiteralsKeepTheirSourceWidth() {
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(40).build());
        for (String input : List.of(
                "class T { String s = \"xxxxxxxxxxxxxxxxxx\\200\"; }",
                "class T { void m() { assert ok : \"xxxxxxxxxxxxx\\200\"; } }")) {
            String output = formatter.format(input);
            assertThat(output).contains(input.contains("assert")
                    ? "        assert ok : \"xxxxxxxxxxxxx\\200\";"
                    : "    String s = \"xxxxxxxxxxxxxxxxxx\\200\";");
            assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(40));
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }

    @Test
    void consecutiveC1ControlsKeepTheirValuesAndEscapeWidths() throws CharacterCodingException {
        String value = "\u0080\u0085\u0090\u009F".repeat(20);
        Formatter formatter = new Formatter(CONFIG);
        String output = formatter.format("class T { String s = \"" + value + STRING_FIELD_END);
        assertThat(output).contains("\\u0080", "\\u0085", "\\u0090", "\\u009F");
        assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(60));
        assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class).stream()
                .map(StringLiteralExpr::asString).collect(joining())).isEqualTo(value);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @Test
    void retainedOctalConcatPiecesUseTheirSourceWidths() {
        for (String spelling : List.of("\\200", "\\0", "\\33", "\\177")) {
            String input = "class T { String s = \"" + spelling.repeat(5) + "\" + \"x\"; }";
            for (int width = 40; width <= 80; width++) {
                Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(width).build());
                String output = formatter.format(input);
                String sameWidth = "Z".repeat(spelling.length());
                assertThat(output.replace(spelling, sameWidth))
                        .as("Retained spelling %s at width %s", spelling, width)
                        .isEqualTo(formatter.format(input.replace(spelling, sameWidth)));
                assertThat(formatter.format(output)).isEqualTo(output);
            }
        }
    }

    @Test
    void ordinaryConcatKeepsItsFirstOperandBesideTheInitializer() {
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(40).build());
        String expression = String.join(CONCAT_SEPARATOR, Collections.nCopies(8, "\"x\""));
        String output = formatter.format("class T { String s = " + expression + "; }");
        assertThat(output).contains("String s = \"x\"");
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @Test
    void printableEscapesKeepTheExistingInitializerLayout() {
        FormatterConfig config = FormatterConfig.builder().lineLength(40).build();
        for (String spelling : List.of("\\101", "\\40", "\\'", "\\s")) {
            String content = spelling.repeat(28 / spelling.length());
            String input = "class T { String s = \"" + content + STRING_FIELD_END;
            String once = new Formatter(config, true).format(input);
            assertThat(once).contains("    String s = \"");
            assertThat(parseSaved(once).findAll(StringLiteralExpr.class).stream()
                    .map(StringLiteralExpr::asString).collect(joining())).isEqualTo(content.translateEscapes());
            Formatter formatter = new Formatter(config);
            String stable = formatter.format(input);
            assertThat(formatter.format(stable)).isEqualTo(stable);
            if (spelling.equals("\\101")) {
                assertThat(stable).isEqualTo(once);
            }
        }
    }

    @Test
    void printableOctalConcatKeepsItsExistingRechunkDecision() {
        FormatterConfig config = FormatterConfig.builder().lineLength(140).build();
        String expression = String.join(CONCAT_SEPARATOR, Collections.nCopies(128, "\"\\101\""));
        String once = new Formatter(config, true).format("class T { T a = " + expression + "; }");
        assertThat(parseSaved(once).findAll(StringLiteralExpr.class)).hasSize(128);
        assertThat(once).contains("\\101");
        assertThat(new Formatter(config).format(once)).isEqualTo(once);
    }

    @TableTest("""
            Scenario                    | Operands | Operand spelling | Layout              | Width | Rechunked?
            Below the threshold         | 127      | \\200\\200\\200  | PLAIN               | 2200  | false
            At the threshold            | 128      | \\200\\200\\200  | PLAIN               | 2200  | true
            Parenthesised chain         | 128      | \\200\\200\\200  | PARENTHESIZED       | 2200  | false
            Operand ends in a backslash | 128      | \\200\\\\        | PLAIN               | 900   | false
            Comment after first operand | 128      | \\200\\200\\200  | COMMENT_AFTER_FIRST | 2200  | false
            """)
    void concatControlsRetainOrRechunkTheirSpellings(
            int operandCount, String spelling, ConcatLayout layout, int width, boolean rechunked)
            throws CharacterCodingException {
        String expression = concatExpression(operandCount, spelling, layout);
        String expected = spelling.translateEscapes().repeat(operandCount);

        for (boolean singlePass : new boolean[] {false, true}) {
            Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(width).build(), singlePass);
            String output = formatter.format("class T { String s = " + expression + "; }");
            assertThat(output).contains(rechunked ? "\\u0080" : "\\200");
            assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(width));
            assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class).stream()
                    .map(StringLiteralExpr::asString).collect(joining())).isEqualTo(expected);
            if (expression.contains("/* retained */")) {
                assertThat(output).containsOnlyOnce("/* retained */");
            }
            if (!singlePass) {
                assertThat(formatter.format(output)).isEqualTo(output);
            }
        }
    }

    private enum ConcatLayout {
        PLAIN, PARENTHESIZED, COMMENT_AFTER_FIRST
    }

    private static String concatExpression(int operandCount, String spelling, ConcatLayout layout) {
        String operand = "\"" + spelling + "\"";
        String chain = String.join(CONCAT_SEPARATOR, Collections.nCopies(operandCount, operand));
        return switch (layout) {
            case PLAIN -> chain;
            case PARENTHESIZED -> "(" + chain + ")";
            case COMMENT_AFTER_FIRST -> operand + " /* retained */" + chain.substring(operand.length());
        };
    }

    @ParameterizedTest(name = PARAMETER_CASE_NAME)
    @MethodSource("textBlockContents")
    void textBlockValuesAndIndentationSurviveEncoding(String spelling, String expected)
            throws CharacterCodingException {
        String input = "class T { String s = \"\"\"\n  " + spelling + "\n  \"\"\"; }";
        for (boolean singlePass : new boolean[] {false, true}) {
            Formatter formatter = new Formatter(CONFIG, singlePass);
            String output = formatter.format(input);
            String saved = encodeAsUtf8(output);
            // JavaParser's asString treats C1 NEL as a line break; use the JDK's text-block processing.
            assertThat(parseSaved(saved).findFirst(TextBlockLiteralExpr.class).orElseThrow()
                    .getValue().stripIndent().translateEscapes())
                    .isEqualTo(expected + "\n");
            assertThat(output).doesNotContain("\0", "\u001B", "\u007F", "\u0080", "\u0085", "\u0090", "\u009F");
            if (expected.indexOf('\u00A0') >= 0) {
                assertThat(output).contains(expected);
            }
            if (!singlePass) {
                assertThat(formatter.format(output)).isEqualTo(output);
            }
        }
    }

    static Stream<Arguments> textBlockContents() {
        String isolated = Character.toString(0xD801);
        return Stream.of(
                Arguments.of(isolated, isolated), Arguments.of("\\uD801", isolated),
                Arguments.of("é😀\u00A0", "é😀\u00A0"), Arguments.of("\\0\\033\\177", "\0\u001B\u007F"),
                Arguments.of("\0\u001B\u007F", "\0\u001B\u007F"),
                Arguments.of("\\u0080\\u0090\\u009F", "\u0080\u0090\u009F"),
                Arguments.of("\u0080\u0090\u009F", "\u0080\u0090\u009F"),
                Arguments.of("\\u0085", "\u0085"),
                Arguments.of("\u0085", "\u0085"),
                Arguments.of("\ttext\t\n    indented\n\t", "\ttext\n  indented\n"),
                Arguments.of("\\\\" + isolated, "\\" + isolated));
    }

    private static JavaParser savedSourceParser() {
        return new JavaParser(new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_25)
                .setPreprocessUnicodeEscapes(true));
    }

    private static CompilationUnit parseSaved(String source) {
        var result = savedSourceParser().parse(source);
        assertThat(result.isSuccessful()).as("Saved source parses: %s", result.getProblems()).isTrue();
        return result.getResult().orElseThrow();
    }

    @Test
    void arraysMeasureExpandedShortStringSpellings() throws CharacterCodingException {
        for (String value : List.of("\0", "\u001B", "\u0080", "\u009F", Character.toString(0xD801))) {
            String values = String.join(", ", Collections.nCopies(10, "\"" + value + "\""));
            String input = "class T { String[] v = {" + values + "}; }";
            for (WrapStyle style : WrapStyle.values()) {
                FormatterConfig config = FormatterConfig.builder().lineLength(50).wrapStyle(style).build();
                for (boolean singlePass : new boolean[] {false, true}) {
                    Formatter formatter = new Formatter(config, singlePass);
                    String output = formatter.format(input);
                    assertThat(output.lines()).allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(50));
                    assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class))
                            .extracting(StringLiteralExpr::asString).containsExactlyElementsOf(Collections.nCopies(10, value));
                    if (!singlePass) {
                        assertThat(formatter.format(output)).isEqualTo(output);
                    }
                }
            }
        }
    }

    @Test
    void compositeValuesMeasureDescendantStringEscapes() throws CharacterCodingException {
        List<String> shapes = List.of(
                "class T { void m() { consume(new String[] {\"%s[31m\", \"%s[0m\"}, value); } }",
                "class T { void m() { consume(value, new String[] {\"%s[31m\", \"%s[0m\"}); } }",
                "class T { String[][] v = {{\"%s[31m\", \"%s[0m\"}, {\"%s[32m\", \"%s[0m\"}}; }",
                "class T { @A(a = \"%s\", b = \"%s\", c = \"%s\") int v; }",
                "class T { void m() { consume((s = \"%s[31m\"), value); } }");
        for (int width = 40; width <= 80; width++) {
            for (boolean singlePass : new boolean[] {false, true}) {
                Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(width).build(), singlePass);
                for (String shape : shapes) {
                    String output = formatter.format(shape.replace("%s", ESCAPE_SPELLING));
                    String ascii = formatter.format(shape.replace("%s", ASCII_ESCAPE_WIDTH));
                    assertThat(output.replace(ESCAPE_SPELLING, ASCII_ESCAPE_WIDTH)).isEqualTo(ascii);
                    assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class))
                            .extracting(StringLiteralExpr::asString).allSatisfy(value -> assertThat(value).contains("\u001B"));
                    if (!singlePass) {
                        assertThat(formatter.format(output)).isEqualTo(output);
                    }
                }
            }
        }
    }

    @Test
    void annotatedLambdaMeasuresEscapedStringValues() throws CharacterCodingException {
        String input = "class T { void m() { consume((@A(value = \"\\u001B[31m\", other = \"\\u001B[0m\") String p) -> { work(); }, value); } }";
        for (int width = 60; width <= 80; width++) {
            for (boolean singlePass : new boolean[] {false, true}) {
                Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(width).build(), singlePass);
                String output = formatter.format(input);
                String ascii = formatter.format(input.replace(ESCAPE_SPELLING, ASCII_ESCAPE_WIDTH));
                assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class))
                        .extracting(StringLiteralExpr::asString).containsExactly("\u001B[31m", "\u001B[0m");
                assertThat(output.replace(ESCAPE_SPELLING, ASCII_ESCAPE_WIDTH)).isEqualTo(ascii);
                if (!singlePass) {
                    assertThat(formatter.format(output)).isEqualTo(output);
                }
            }
        }
    }

    @Test
    void annotatedForEachAndTypeArgumentsMeasureEscapedStrings() throws CharacterCodingException {
        List<String> shapes = List.of(
                "class T { void m() { for (@A(\"%s[31m%s[0m%s[1m\") String s : valuesWithLongEnoughIdentifier) { work(s); } } }",
                "class T { java.util.Map<@A(\"%s[31m%s[0m\") String, @A(\"%s[32m%s[0m\") String> v; }");
        for (int width = 60; width <= 100; width++) {
            for (WrapStyle style : WrapStyle.values()) {
                for (boolean singlePass : new boolean[] {false, true}) {
                    Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(width).wrapStyle(style).build(), singlePass);
                    for (String shape : shapes) {
                        String input = shape.replace("%s", ESCAPE_SPELLING);
                        String output = formatter.format(input);
                        String ascii = formatter.format(shape.replace("%s", ASCII_ESCAPE_WIDTH));
                        assertThat(output.replace(ESCAPE_SPELLING, ASCII_ESCAPE_WIDTH)).isEqualTo(ascii);
                        assertThat(parseSaved(encodeAsUtf8(output)).findAll(StringLiteralExpr.class))
                                .extracting(StringLiteralExpr::asString)
                                .containsExactlyElementsOf(parseSaved(input).findAll(StringLiteralExpr.class).stream()
                                        .map(StringLiteralExpr::asString).toList());
                        if (!singlePass) {
                            assertThat(formatter.format(output)).isEqualTo(output);
                        }
                    }
                }
            }
        }
    }
}
