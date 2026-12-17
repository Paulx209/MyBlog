package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;

import cn.timothy.blog.config.BlogUploadProperties;
import cn.timothy.blog.config.BosConfig;
import cn.timothy.blog.service.BccStsCredentialsProvider;
import cn.timothy.blog.service.BosStorageService;
import cn.timothy.blog.service.LocalFileStorageService;
import cn.timothy.blog.service.StorageService;
import com.baidubce.services.bos.BosClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class StorageConfigurationTests {

    private final ApplicationContextRunner context = new ApplicationContextRunner()
        .withUserConfiguration(TestConfig.class).withBean(ObjectMapper.class, ObjectMapper::new);

    @Test
    void localIsTheDefaultAndNeedsNoCloudCredentials() {
        context.run(app -> {
            assertThat(app).hasNotFailed().hasSingleBean(StorageService.class)
                .hasSingleBean(LocalFileStorageService.class).doesNotHaveBean(BosClient.class)
                .doesNotHaveBean(BccStsCredentialsProvider.class);
        });
    }

    @Test
    void bosIsExclusiveAndDoesNotFetchMetadataWhileCreatingTheContext() {
        context.withPropertyValues("blog.uploads.provider=bos", "blog.bos.bucket=etge209",
            "blog.bos.public-base-url=https://etge209.bj.bcebos.com").run(app -> {
                assertThat(app).hasNotFailed().hasSingleBean(StorageService.class)
                    .hasSingleBean(BosStorageService.class).hasSingleBean(BosClient.class)
                    .doesNotHaveBean(LocalFileStorageService.class);
            });
    }

    @Test
    void rejectsIncompleteBosConfigurationAndUnknownProviders() {
        context.withPropertyValues("blog.uploads.provider=bos").run(app -> assertThat(app).hasFailed());
        context.withPropertyValues("blog.uploads.provider=typo").run(app -> assertThat(app).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(BlogUploadProperties.class)
    @Import({BosConfig.class, LocalFileStorageService.class, BosStorageService.class})
    static class TestConfig {}
}
