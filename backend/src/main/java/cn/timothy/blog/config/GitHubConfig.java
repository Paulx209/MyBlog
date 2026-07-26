package cn.timothy.blog.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BlogGitHubProperties.class)
public class GitHubConfig {
}
