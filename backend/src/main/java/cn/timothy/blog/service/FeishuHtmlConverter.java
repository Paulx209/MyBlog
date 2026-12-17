package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.FeishuImportWarning;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

@Component
public class FeishuHtmlConverter {

    private static final Pattern FEISHU_IMAGE_PLACEHOLDER = Pattern.compile("\\{\\{FEISHU_IMAGE_(\\d+)\\}\\}");

    public ConversionResult convert(String html) {
        List<String> imageUrls = new ArrayList<>();
        Document doc = Jsoup.parse(html);
        StringBuilder markdown = new StringBuilder();
        List<FeishuImportWarning> warnings = new ArrayList<>();

        Element body = doc.body();
        if (body == null) {
            return new ConversionResult("", imageUrls, warnings);
        }

        // Extract title from first h1 or <title> tag
        String title = "";
        Element h1 = body.selectFirst("h1");
        if (h1 != null && !h1.text().isBlank()) {
            title = h1.text().trim();
        } else {
            String docTitle = doc.title();
            if (docTitle != null && !docTitle.isBlank()) {
                title = docTitle.trim();
            }
        }

        // Extract cover from first image if it's at the top
        String coverUrl = "";
        Element firstImg = body.selectFirst("img");
        if (firstImg != null) {
            String src = firstImg.attr("abs:src");
            if (!src.isBlank()) {
                coverUrl = src;
            }
        }

        // Walk body children
        for (Node node : body.childNodes()) {
            if (node instanceof Element element) {
                convertElement(element, markdown, imageUrls, warnings);
            }
        }

        return new ConversionResult(markdown.toString().trim(), imageUrls, warnings);
    }

    public String replaceImagePlaceholders(String markdown, List<String> cosUrls) {
        String result = markdown;
        for (int i = 0; i < cosUrls.size(); i++) {
            result = result.replace("{{FEISHU_IMAGE_" + i + "}}", cosUrls.get(i));
        }
        return result;
    }

    private void convertElement(Element el, StringBuilder out, List<String> imageUrls, List<FeishuImportWarning> warnings) {
        String tagName = el.tagName().toLowerCase();

        switch (tagName) {
            case "h1", "h2", "h3", "h4", "h5", "h6" -> {
                int level = Integer.parseInt(tagName.substring(1));
                appendLine(out, "#".repeat(level) + " " + el.text().trim());
            }
            case "p" -> {
                String text = el.text().trim();
                if (!text.isEmpty()) {
                    appendLine(out, text);
                }
                appendLine(out, "");
            }
            case "br" -> out.append("\n");
            case "strong", "b" -> out.append("**").append(el.text().trim()).append("**");
            case "em", "i" -> out.append("*").append(el.text().trim()).append("*");
            case "code" -> {
                if (el.parent() != null && el.parent().tagName().equals("pre")) {
                    out.append(el.text());
                } else {
                    out.append("`").append(el.text().trim()).append("`");
                }
            }
            case "pre" -> {
                String lang = "";
                Element codeEl = el.selectFirst("code");
                if (codeEl != null) {
                    String className = codeEl.className();
                    Matcher m = Pattern.compile("language-(\\w+)").matcher(className);
                    if (m.find()) lang = m.group(1);
                    appendLine(out, "```" + lang);
                    appendLine(out, codeEl.text());
                } else {
                    appendLine(out, "```");
                    appendLine(out, el.text());
                }
                appendLine(out, "```");
                appendLine(out, "");
            }
            case "blockquote" -> {
                String text = el.text().trim();
                for (String line : text.split("\n")) {
                    appendLine(out, "> " + line);
                }
                appendLine(out, "");
            }
            case "ul" -> {
                for (Element li : el.select("> li")) {
                    appendLine(out, "- " + li.text().trim());
                }
                appendLine(out, "");
            }
            case "ol" -> {
                int idx = 1;
                for (Element li : el.select("> li")) {
                    appendLine(out, idx++ + ". " + li.text().trim());
                }
                appendLine(out, "");
            }
            case "table" -> convertTable(el, out);
            case "hr" -> {
                appendLine(out, "---");
                appendLine(out, "");
            }
            case "img" -> {
                String src = el.attr("abs:src");
                if (!src.isBlank()) {
                    int idx = imageUrls.size();
                    imageUrls.add(src);
                    String alt = el.attr("alt");
                    appendLine(out, "![" + alt + "]({{FEISHU_IMAGE_" + idx + "}})");
                }
            }
            case "div", "section", "article", "main", "aside" -> {
                // Recurse into block containers
                for (Node node : el.childNodes()) {
                    if (node instanceof Element childEl) {
                        convertElement(childEl, out, imageUrls, warnings);
                    } else if (node instanceof TextNode tn) {
                        String text = tn.text().trim();
                        if (!text.isEmpty()) {
                            out.append(text);
                        }
                    }
                }
                appendLine(out, "");
            }
            case "a" -> {
                String href = el.attr("abs:href");
                String text = el.text().trim();
                out.append("[").append(text).append("](").append(href).append(")");
            }
            case "span" -> out.append(el.text());
            default -> {
                // fallback: just text content
                String text = el.text().trim();
                if (!text.isEmpty()) {
                    out.append(text);
                }
            }
        }
    }

    private void convertTable(Element table, StringBuilder out) {
        Elements headers = table.select("thead th");
        if (headers.isEmpty()) headers = table.select("thead td");

        if (!headers.isEmpty()) {
            // Header row
            for (Element th : headers) {
                out.append("| ").append(th.text().trim()).append(" ");
            }
            out.append("|\n");
            // Separator
            for (int i = 0; i < headers.size(); i++) {
                out.append("|---");
            }
            out.append("|\n");
        }

        // Body rows
        Elements rows = table.select("tbody tr");
        if (rows.isEmpty()) rows = table.select("tr");
        for (Element row : rows) {
            Elements cells = row.select("td");
            if (cells.isEmpty()) cells = row.select("th");
            for (Element cell : cells) {
                out.append("| ").append(cell.text().trim()).append(" ");
            }
            out.append("|\n");
        }
        appendLine(out, "");
    }

    private void appendLine(StringBuilder sb, String line) {
        if (!line.isEmpty() || sb.length() == 0 || sb.charAt(sb.length() - 1) != '\n') {
            sb.append(line);
        }
        if (!line.isEmpty()) {
            sb.append("\n");
        }
    }

    public record ConversionResult(String markdown, List<String> imageUrls, List<FeishuImportWarning> warnings) {}
}
