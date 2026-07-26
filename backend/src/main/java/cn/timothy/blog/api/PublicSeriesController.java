package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.SeriesDetailResponse;
import cn.timothy.blog.api.dto.SeriesSummaryResponse;
import cn.timothy.blog.service.SeriesQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/series")
public class PublicSeriesController {

    private final SeriesQueryService seriesQueryService;

    public PublicSeriesController(SeriesQueryService seriesQueryService) {
        this.seriesQueryService = seriesQueryService;
    }

    @GetMapping
    List<SeriesSummaryResponse> list() {
        return seriesQueryService.listPublishedSeries();
    }

    @GetMapping("/{slug}")
    SeriesDetailResponse detail(@PathVariable String slug) {
        return seriesQueryService.getPublishedSeries(slug);
    }
}
