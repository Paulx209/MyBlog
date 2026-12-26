package cn.timothy.blog.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ArticleWordCountTests {
    @Test
    void countsVisibleTextAndCodeWithoutDuplicateTitleOrUrls() {
        String markdown = """
            # 一致性

            **你好** [Redis](https://example.com/path) 42
            ![图注](https://example.com/img.jpg)
            https://example.org
            """;
        assertThat(ArticleWordCount.count("一致性", markdown)).isEqualTo(4);
        assertThat(ArticleWordCount.count("一致性", markdown + "更新")).isEqualTo(6);
        assertThat(ArticleWordCount.count("其他", markdown)).isEqualTo(7);
        assertThat(ArticleWordCount.count("示例", "~~~java\nint x = 3;\n~~~")).isEqualTo(3);
        assertThat(ArticleWordCount.count("示例", "  ")).isZero();
    }
}
