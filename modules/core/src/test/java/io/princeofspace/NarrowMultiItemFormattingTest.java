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
}
