package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.WrapStyle;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NarrowMultiItemFormattingTest {
    @Test
    void wrapsShortMultiItemListsAndKeepsSingleItemsInline() {
        String source = """
                class T {
                    void f(String a, int b) {
                        doSomething(a, b);
                        int[] values = {1, 2, 3};
                        single(a);
                        Person.builder().name(a).build();
                    }
                }
                """;
        String expected = """
                class T {
                    void f(
                            String a,
                            int b
                    ) {
                        doSomething(
                                a,
                                b
                        );
                        int[] values = {
                                1,
                                2,
                                3
                        };
                        single(a);
                        Person
                            .builder()
                            .name(a)
                            .build();
                    }
                }
                """;
        Formatter formatter = new Formatter(FormatterConfig.builder().wrapStyle(WrapStyle.NARROW).build());
        assertThat(formatter.format(source)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
    }

    @Test
    void retainsSwitchLabelsAndTrailingLambdaLayout() {
        String source = """
                class T {
                    int f(int x) { return switch(x) { case 1, 2 -> 3; default -> 4; }; }
                    Object m() { return f(1, () -> 2); }
                }
                """;
        Formatter formatter = new Formatter(FormatterConfig.builder().wrapStyle(WrapStyle.NARROW).build());
        String output = formatter.format(source);
        assertThat(output).contains("case 1, 2 -> 3;")
                .contains("return f(1, () -> 2);");
        assertThat(formatter.format(output)).isEqualTo(output);
    }


    @Test
    void alignsBlockLambdaWithOtherArguments() {
        String source = "class T { void m() { call(() -> { work(); }, x); } }";
        String expected = """
                class T {
                    void m() {
                        call(
                                () -> {
                                    work();
                                },
                                x
                        );
                    }
                }
                """;
        Formatter formatter = new Formatter(FormatterConfig.builder().wrapStyle(WrapStyle.NARROW).build());
        assertThat(formatter.format(source)).isEqualTo(expected);
        assertThat(formatter.format(expected)).isEqualTo(expected);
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
    @Test
    void wrapsLogicalOperatorsAndAlignsNestedChains() {
        String input = "class T { java.util.function.Predicate<String> p = value -> value != null && "
                + "value.trim().length() > 3 && value.startsWith(\"prefix\"); "
                + "boolean f(boolean a, boolean b) { return a || b; } }";
        for (IndentStyle style : IndentStyle.values()) {
            String unit = style == IndentStyle.TABS ? "\t" : "    ";
            Formatter formatter = new Formatter(FormatterConfig.builder()
                    .lineLength(80)
                    .wrapStyle(WrapStyle.NARROW)
                    .indentStyle(style)
                    .indentSize(style == IndentStyle.TABS ? 1 : 4)
                    .build());
            String output = formatter.format(input);
            assertThat(output).contains(unit.repeat(3) + "value -> value != null\n"
                    + unit.repeat(5) + "&& value\n"
                    + unit.repeat(6) + ".trim()\n"
                    + unit.repeat(6) + ".length() > 3\n"
                    + unit.repeat(5) + "&& value.startsWith(\"prefix\");")
                    .contains("return a\n" + unit.repeat(4) + "|| b;");
            assertThat(formatter.format(output)).isEqualTo(output);
        }
    }

}
