package cn.timothy.blog.api;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.timothy.blog.api.dto.PresenceStatusResponse;
import cn.timothy.blog.api.dto.PresenceViewerHeartbeatRequest;
import cn.timothy.blog.config.BlogLoggingProperties;
import cn.timothy.blog.config.BlogPresenceProperties;
import cn.timothy.blog.service.BlogException;
import cn.timothy.blog.service.BoundedFixedWindowRateLimiter;
import cn.timothy.blog.service.PresenceService;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class PresenceControllerRateLimitTests {

    @Test
    void thirtyFirstHeartbeatIsRejectedBeforeServiceAccess() {
        PresenceService service = mock(PresenceService.class);
        PresenceStatusResponse response = new PresenceStatusResponse(false, null, List.of(), 1);
        when(service.recordViewer("visitor")).thenReturn(response);
        BlogLoggingProperties logging = new BlogLoggingProperties();
        PresenceController controller = new PresenceController(
            service,
            new BlogPresenceProperties(),
            new ClientRequestInfo(logging),
            new BoundedFixedWindowRateLimiter(Clock.systemUTC(), 100)
        );
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.8");
        PresenceViewerHeartbeatRequest body = new PresenceViewerHeartbeatRequest("visitor");

        for (int attempt = 0; attempt < 30; attempt++) {
            controller.viewerHeartbeat(body, request);
        }

        assertThatThrownBy(() -> controller.viewerHeartbeat(body, request))
            .isInstanceOf(BlogException.class)
            .extracting(ex -> ((BlogException) ex).getCode())
            .isEqualTo("RATE_LIMITED");
        verify(service, times(30)).recordViewer("visitor");
    }
}
