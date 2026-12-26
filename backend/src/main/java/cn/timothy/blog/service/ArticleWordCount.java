package cn.timothy.blog.service;

import java.util.regex.Pattern;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;
import org.springframework.util.ConcurrentLruCache;

final class ArticleWordCount extends AbstractVisitor {
    private static final Parser PARSER = Parser.builder().build();
    private static final Pattern WORD = Pattern.compile(
        "(?i)https?://[^\\s\\p{IsHan}]+|([\\p{IsHan}]|[a-z0-9]+)");
    // Reads also update updated_at. Key by the actual content, and bound retained text.
    private record Article(String title, String markdown) {}
    private static final ConcurrentLruCache<Article, Integer> COUNTS =
        new ConcurrentLruCache<>(64, ArticleWordCount::compute);
    private int total;

    static int count(String title, String markdown) {
        if (markdown == null || markdown.isBlank()) return 0;
        Article article = new Article(title, markdown);
        return markdown.length() <= 65536 ? COUNTS.get(article) : compute(article);
    }

    private static int compute(Article article) {
        var document = PARSER.parse(article.markdown());
        if (document.getFirstChild() instanceof Heading heading && heading.getLevel() == 1
            && heading.getFirstChild() instanceof Text text && text.getNext() == null
            && text.getLiteral().strip().equalsIgnoreCase(article.title())) {
            heading.unlink();
        }
        var counter = new ArticleWordCount();
        document.accept(counter);
        return counter.total;
    }

    private void add(String text) {
        var matcher = WORD.matcher(text);
        while (matcher.find()) {
            if (matcher.start(1) >= 0) total++;
        }
    }

    @Override public void visit(Image image) { /* Skip alt text and image paths. */ }
    @Override public void visit(Text text) { add(text.getLiteral()); }
    @Override public void visit(Code code) { add(code.getLiteral()); }
    @Override public void visit(FencedCodeBlock code) { add(code.getLiteral()); }
    @Override public void visit(IndentedCodeBlock code) { add(code.getLiteral()); }
}
