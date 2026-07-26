package cn.timothy.blog.api;

import cn.timothy.blog.service.SeoFeedService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SeoFeedController {

    private final SeoFeedService seoFeedService;

    public SeoFeedController(SeoFeedService seoFeedService) {
        this.seoFeedService = seoFeedService;
    }

    @GetMapping(value = "/rss.xml", produces = "application/rss+xml; charset=UTF-8")
    String rss() {
        return seoFeedService.rss();
    }

    @GetMapping(value = "/sitemap.xml", produces = "application/xml; charset=UTF-8")
    String sitemap() {
        return seoFeedService.sitemap();
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    ResponseEntity<String> robots() {
        return ResponseEntity.ok(seoFeedService.robots());
    }
}
