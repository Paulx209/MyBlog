package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.AdminSeriesDetailResponse;
import cn.timothy.blog.api.dto.AdminSeriesSummaryResponse;
import cn.timothy.blog.api.dto.PostSummaryResponse;
import cn.timothy.blog.api.dto.SeriesChapterRequest;
import cn.timothy.blog.api.dto.SeriesOrderRequest;
import cn.timothy.blog.api.dto.SeriesRequest;
import cn.timothy.blog.service.SeriesAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/series")
public class AdminSeriesController {

    private final SeriesAdminService seriesAdminService;

    public AdminSeriesController(SeriesAdminService seriesAdminService) {
        this.seriesAdminService = seriesAdminService;
    }

    @GetMapping
    List<AdminSeriesSummaryResponse> list() {
        return seriesAdminService.listSeries();
    }

    @GetMapping("/available-posts")
    List<PostSummaryResponse> availablePosts() {
        return seriesAdminService.availablePosts();
    }

    @PostMapping
    AdminSeriesDetailResponse create(@Valid @RequestBody SeriesRequest request) {
        return seriesAdminService.createSeries(request);
    }

    @GetMapping("/{id}")
    AdminSeriesDetailResponse detail(@PathVariable Long id) {
        return seriesAdminService.getSeries(id);
    }

    @PutMapping("/{id}")
    AdminSeriesDetailResponse update(@PathVariable Long id, @Valid @RequestBody SeriesRequest request) {
        return seriesAdminService.updateSeries(id, request);
    }

    @DeleteMapping("/{id}")
    void delete(@PathVariable Long id) {
        seriesAdminService.deleteSeries(id);
    }

    @PostMapping("/{id}/publish")
    AdminSeriesDetailResponse publish(@PathVariable Long id) {
        return seriesAdminService.publishSeries(id);
    }

    @PostMapping("/{id}/unpublish")
    AdminSeriesDetailResponse unpublish(@PathVariable Long id) {
        return seriesAdminService.unpublishSeries(id);
    }

    @PostMapping("/{id}/chapters")
    AdminSeriesDetailResponse addChapter(
        @PathVariable Long id,
        @Valid @RequestBody SeriesChapterRequest request
    ) {
        return seriesAdminService.addChapter(id, request.postId());
    }

    @DeleteMapping("/{id}/chapters/{postId}")
    AdminSeriesDetailResponse removeChapter(@PathVariable Long id, @PathVariable Long postId) {
        return seriesAdminService.removeChapter(id, postId);
    }

    @PutMapping("/{id}/chapters/order")
    AdminSeriesDetailResponse reorder(
        @PathVariable Long id,
        @Valid @RequestBody SeriesOrderRequest request
    ) {
        return seriesAdminService.reorderChapters(id, request);
    }
}
