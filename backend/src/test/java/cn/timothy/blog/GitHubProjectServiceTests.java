package cn.timothy.blog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.timothy.blog.api.dto.GitHubProfileResponse;
import cn.timothy.blog.api.dto.GitHubProjectCollectionResponse;
import cn.timothy.blog.config.BlogGitHubProperties;
import cn.timothy.blog.domain.SiteProfile;
import cn.timothy.blog.repository.SiteProfileRepository;
import cn.timothy.blog.service.GitHubProjectClient;
import cn.timothy.blog.service.GitHubProjectService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GitHubProjectServiceTests {

    @Mock
    private GitHubProjectClient gitHubProjectClient;

    @Mock
    private SiteProfileRepository siteProfileRepository;

    private GitHubProjectService service;

    @BeforeEach
    void setUp() {
        BlogGitHubProperties properties = new BlogGitHubProperties();
        properties.setCacheMinutes(30);
        service = new GitHubProjectService(gitHubProjectClient, siteProfileRepository, properties);

        SiteProfile profile = new SiteProfile();
        profile.setGithubUrl("https://github.com/Paulx209");
        when(siteProfileRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(profile));
    }

    @Test
    void successfulResponseIsCached() {
        GitHubProjectCollectionResponse response = new GitHubProjectCollectionResponse(
            new GitHubProfileResponse("Paulx209", "https://github.com/Paulx209", "", null, 13, 2),
            List.of()
        );
        when(gitHubProjectClient.fetch("Paulx209")).thenReturn(response);

        assertThat(service.getProjects()).isSameAs(response);
        assertThat(service.getProjects()).isSameAs(response);

        verify(gitHubProjectClient, times(1)).fetch("Paulx209");
    }

    @Test
    void githubFailureFallsBackToPublicSnapshot() {
        when(gitHubProjectClient.fetch("Paulx209")).thenThrow(new IllegalStateException("rate limited"));

        GitHubProjectCollectionResponse response = service.getProjects();

        assertThat(response.profile().login()).isEqualTo("Paulx209");
        assertThat(response.repositories()).hasSize(10);
        assertThat(response.repositories().get(0).name()).isEqualTo("mini-agent");
        assertThat(response.repositories()).allMatch(repository -> !repository.htmlUrl().isBlank());
    }
}
