package io.princeofspace;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.JavaLanguageLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Issue #108: splitting a long string literal that is the target of a member access must keep the
 * access bound to the whole string. {@code .} binds tighter than {@code +}, so an unparenthesized
 * {@code "a" + "b".formatted(x)} applies to the last chunk only and silently changes the program.
 * The fix landed in #89 and shipped in 2.3.0; this locks in the shape #108 reported, which had no
 * test of its own.
 */
class SplitLiteralMemberAccessReproducerTest {

    private static final String MESSAGE =
            "Versions retrieval resulted in OCPI %s status code, error message: %s";

    /** The issue's reproducer, laid out the way 2.2.0 had already formatted it. */
    private static final String ISSUE_REPRODUCER = """
            class Formatted {
                static class RegistrationException extends RuntimeException {
                    RegistrationException(String message) {
                        super(message);
                    }

                    static RegistrationException unableToUseClientsApi(String message) {
                        return new RegistrationException(message);
                    }
                }

                interface ResponseWrapper {
                    int getStatusCode();

                    String getStatusMessage();
                }

                static void handle(ResponseWrapper response) {
                    if (response.getStatusCode() != 1000) {
                        throw RegistrationException.unableToUseClientsApi(
                                "%s".formatted(
                                        response.getStatusCode(), response.getStatusMessage()
                                )
                        );
                    }
                }
            }
            """.replace("%s", MESSAGE);

    static Stream<Arguments> memberAccesses() {
        return Stream.of(
                Arguments.of(".formatted(code, message)"),
                Arguments.of(".repeat(2)"),
                Arguments.of(".concat(\"!\")"),
                Arguments.of(".transform(String::toUpperCase)"));
    }

    @ParameterizedTest(name = "lineLength={0}")
    @ValueSource(ints = {80, 100, 120})
    void issueReproducer_chunkedLiteralKeepsFormattedBoundToTheWholeMessage(int lineLength) {
        Formatter formatter = new Formatter(FormatterConfig.builder()
                .lineLength(lineLength)
                .javaLanguageLevel(JavaLanguageLevel.of(25))
                .build());

        String output = formatter.format(ISSUE_REPRODUCER);

        MethodCallExpr formatted = soleMemberCall(output, "formatted");
        assertThat(formatted.getArguments())
                .as("the call keeps both arguments")
                .extracting(Expression::toString)
                .containsExactly("response.getStatusCode()", "response.getStatusMessage()");
        Expression receiver = formatted.getScope().orElseThrow();
        assertThat(stringValue(receiver))
                .as(".formatted must apply to the whole message, not only its last chunk")
                .isEqualTo(MESSAGE);
        assertSplitIntoSeveralChunks(receiver);
        assertNoLineLongerThan(output, lineLength);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("memberAccesses")
    void chunkedLiteral_keepsEveryMemberAccessBoundToTheWholeLiteral(String memberAccess) {
        Formatter formatter = new Formatter(FormatterConfig.builder().lineLength(60).build());
        String input = "class T { String value = \"%s\"%s; }".formatted(MESSAGE, memberAccess);

        String output = formatter.format(input);

        MethodCallExpr call = soleMemberCall(output, methodName(memberAccess));
        Expression receiver = call.getScope().orElseThrow();
        assertThat(stringValue(receiver)).isEqualTo(MESSAGE);
        assertSplitIntoSeveralChunks(receiver);
        assertNoLineLongerThan(output, 60);
        assertThat(formatter.format(output)).isEqualTo(output);
    }

    private static String methodName(String memberAccess) {
        return memberAccess.substring(1, memberAccess.indexOf('('));
    }

    private static MethodCallExpr soleMemberCall(String source, String methodName) {
        List<MethodCallExpr> calls = StaticJavaParser.parse(source).findAll(
                MethodCallExpr.class, call -> call.getNameAsString().equals(methodName));
        assertThat(calls).as("exactly one %s() call in:%n%s", methodName, source).hasSize(1);
        return calls.get(0);
    }

    /** Guards against the test passing vacuously because the receiver was never split. */
    private static void assertSplitIntoSeveralChunks(Expression receiver) {
        assertThat(receiver.findAll(StringLiteralExpr.class))
                .as("the receiver is split into several chunks at this width")
                .hasSizeGreaterThan(1);
    }

    /** Value of an expression built only from string literals, {@code +}, and parentheses. */
    private static String stringValue(Expression expression) {
        if (expression instanceof EnclosedExpr enclosed) {
            return stringValue(enclosed.getInner());
        }
        if (expression instanceof StringLiteralExpr literal) {
            return literal.asString();
        }
        if (expression instanceof BinaryExpr binary && binary.getOperator() == BinaryExpr.Operator.PLUS) {
            return stringValue(binary.getLeft()) + stringValue(binary.getRight());
        }
        throw new AssertionError("not a constant string expression: " + expression);
    }

    private static void assertNoLineLongerThan(String formatted, int maxLineLength) {
        String[] lines = formatted.split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            assertThat(lines[i].length())
                    .as("line %d must not exceed maxLineLength=%d: %s", i, maxLineLength, lines[i])
                    .isLessThanOrEqualTo(maxLineLength);
        }
    }
}
