package io.princeofspace;

import io.princeofspace.model.FormatterConfig;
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

}
