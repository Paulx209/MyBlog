package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.GitHubProjectCollectionResponse;
import cn.timothy.blog.service.GitHubProjectService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/github-projects")
public class GitHubProjectController {

    private final GitHubProjectService gitHubProjectService;

    public GitHubProjectController(GitHubProjectService gitHubProjectService) {
        this.gitHubProjectService = gitHubProjectService;
    }

    @GetMapping
    GitHubProjectCollectionResponse projects() {
        return gitHubProjectService.getProjects();
    }
}
