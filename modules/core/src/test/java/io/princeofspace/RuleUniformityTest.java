package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * High-level “macro shape” checks that {@link WrapStyle} means the same thing across list-like
 * constructs: {@code WIDE} packs greedily, {@code BALANCED} and {@code NARROW} go tall when
 * wrapping (one element per continuation line) for the same long argument list.
 */
class RuleUniformityTest {

    @Test
    void widePacksLongArgumentListTighterThanBalanced() {
        String input =
                """
                class T {
                    void m() {
                        f(a, b, c, d, e, f, g, h, i, j);
                    }
                    void f(int a, int b, int c, int d, int e, int f, int g, int h, int i, int j) {}
                }
                """;
        Formatter wide =
                new Formatter(
                        FormatterConfig.builder()
                                .lineLength(40)
                                .wrapStyle(WrapStyle.WIDE)
                                .closingParenOnNewLine(false)
                                .build());
        Formatter balanced =
                new Formatter(
                        FormatterConfig.builder()
                                .lineLength(40)
                                .wrapStyle(WrapStyle.BALANCED)
                                .closingParenOnNewLine(false)
                                .build());
        String wideOut = wide.format(input);
        String balOut = balanced.format(input);
        assertThat(balOut.lines().count())
                .as("BALANCED one-arg-per-line when wrapped should use more lines than WIDE")
                .isGreaterThan(wideOut.lines().count());
        assertThat(wide.format(wideOut)).isEqualTo(wideOut);
        assertThat(balanced.format(balOut)).isEqualTo(balOut);
    }

    @Test
    void narrowMatchesBalancedTallShapeForMethodArguments() {
        String input =
                """
                class T {
                    void m() {
                        f(a, b, c, d, e, f, g, h, i, j);
                    }
                    void f(int a, int b, int c, int d, int e, int f, int g, int h, int i, int j) {}
                }
                """;
        Formatter narrow =
                new Formatter(
                        FormatterConfig.builder()
                                .lineLength(40)
                                .wrapStyle(WrapStyle.NARROW)
                                .closingParenOnNewLine(false)
                                .build());
        Formatter balanced =
                new Formatter(
                        FormatterConfig.builder()
                                .lineLength(40)
                                .wrapStyle(WrapStyle.BALANCED)
                                .closingParenOnNewLine(false)
                                .build());
        String n = narrow.format(input);
        String b = balanced.format(input);
        assertThat(n.lines().count())
                .as("NARROW and BALANCED both use one-arg-per-line when args wrap")
                .isEqualTo(b.lines().count());
        assertThat(narrow.format(n)).isEqualTo(n);
    }
    @Test
    void narrowWrapsShortNestedChainsAndPreservesSimpleCalls() {
        Formatter formatter = new Formatter(FormatterConfig.builder().wrapStyle(WrapStyle.NARROW).build());
        String input = """
                class T {
                    void f() {
                        Object result = Person.builder().license(License.builder().id("id").build()).build();
                        simple.call();
                    }
                }
                """;
        String output = formatter.format(input);
        assertThat(output).contains("Person\n            .builder()")
                .contains("License\n                .builder()\n                .id(\"id\")\n                .build()")
                .contains("simple.call();");
        assertThat(formatter.format(output)).isEqualTo(output);
    }
    @Test
    void narrowNestedChainsFollowTernaryIndentWithSpacesAndTabs() {
        String input = "class T { Object f(boolean longConditionName) { return longConditionName ? "
                + "firstReceiver.first().second() : secondReceiver.first().second(); } }";
        for (IndentStyle style : IndentStyle.values()) {
            String unit = style == IndentStyle.TABS ? "\t" : "    ";
            Formatter formatter = new Formatter(FormatterConfig.builder()
                    .lineLength(40)
                    .wrapStyle(WrapStyle.NARROW)
                    .indentStyle(style)
                    .indentSize(style == IndentStyle.TABS ? 1 : 4)
                    .build());
            String output = formatter.format(input);
            assertThat(output).contains(unit.repeat(4) + "? firstReceiver\n"
                    + unit.repeat(5) + ".first()\n" + unit.repeat(5) + ".second()")
                    .contains(unit.repeat(4) + ": secondReceiver\n"
                            + unit.repeat(5) + ".first()\n" + unit.repeat(5) + ".second()");
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }
}
