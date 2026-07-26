package cn.timothy.blog.service;

import cn.timothy.blog.config.BlogSiteProperties;
import cn.timothy.blog.domain.SiteProfile;
import cn.timothy.blog.repository.SiteProfileRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SiteProfileInitializer implements ApplicationRunner {

    private static final String AVATAR_URL = "https://avatars.githubusercontent.com/u/163737429?v=4";
    private static final String BIO = "梦想是成为一名程序员";
    private static final String EMAIL = "geentao05@gmail.com";
    private static final String LOCATION = "北京";
    private static final String GITHUB_URL = "https://github.com/Paulx209";

    private final SiteProfileRepository siteProfileRepository;
    private final BlogSiteProperties siteProperties;

    public SiteProfileInitializer(
        SiteProfileRepository siteProfileRepository,
        BlogSiteProperties siteProperties
    ) {
        this.siteProfileRepository = siteProfileRepository;
        this.siteProperties = siteProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        SiteProfile existing = siteProfileRepository.findFirstByOrderByIdAsc().orElse(null);
        if (existing != null) {
            if (existing.getSiteName() == null || existing.getSiteName().isBlank()) {
                existing.setSiteName(siteProperties.getDefaultSiteName());
                siteProfileRepository.save(existing);
            }
            return;
        }

        SiteProfile profile = new SiteProfile();
        profile.setSiteName(siteProperties.getDefaultSiteName());
        profile.setDisplayName(siteProperties.getDefaultDisplayName());
        profile.setAvatarUrl(AVATAR_URL);
        profile.setBio(BIO);
        profile.setEmail(EMAIL);
        profile.setLocation(LOCATION);
        profile.setBlogSince("2026-06-01");
        profile.setGithubUrl(GITHUB_URL);
        profile.setRssUrl("/rss.xml");
        siteProfileRepository.save(profile);
    }
}
