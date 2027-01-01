package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.VisitorAnalytics.Detail;
import cn.timothy.blog.api.dto.ErrorResponse;
import cn.timothy.blog.api.dto.VisitorAnalytics.Overview;
import cn.timothy.blog.api.dto.VisitorAnalytics.Visits;
import cn.timothy.blog.service.VisitorAnalyticsService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/analytics")
public class AdminVisitorController {
    private final VisitorAnalyticsService analytics;

    public AdminVisitorController(VisitorAnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/overview")
    Overview overview(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return analytics.overview(from, to);
    }

    @GetMapping("/visits")
    Visits visits(@RequestParam LocalDate from, @RequestParam LocalDate to,
                  @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="") String search,
                  @RequestParam(defaultValue="") String path, @RequestParam(defaultValue="false") boolean live) {
        return analytics.visits(from, to, page, search, path, live);
    }

    @GetMapping("/visitor")
    Detail visitor(@RequestParam long id, @RequestParam(required=false) Long before) {
        return analytics.detail(id, before);
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalidQuery() {
        return new ErrorResponse("BAD_REQUEST", "访客查询参数无效", LocalDateTime.now());
    }
}
