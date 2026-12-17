package cn.timothy.blog.config;

import cn.timothy.blog.service.BccStsCredentialsProvider;
import com.baidubce.services.bos.BosClient;
import com.baidubce.services.bos.BosClientConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "blog.uploads", name = "provider", havingValue = "bos")
@EnableConfigurationProperties(BlogBosProperties.class)
public class BosConfig {

    @Bean(destroyMethod = "shutdown")
    public BosClient bosClient(BlogBosProperties properties) {
        properties.validate();
        BosClientConfiguration config = new BosClientConfiguration();
        config.setEndpoint(properties.getEndpoint());
        config.setConnectionTimeoutInMillis(3000);
        config.setSocketTimeoutInMillis(15000);
        config.setMaxConnections(8);
        // Credentials are supplied per request so refreshing cannot mix AK, SK and token between threads.
        return new BosClient(config);
    }

    @Bean
    public BccStsCredentialsProvider bosCredentials(ObjectMapper mapper) {
        return new BccStsCredentialsProvider(mapper);
    }
}
