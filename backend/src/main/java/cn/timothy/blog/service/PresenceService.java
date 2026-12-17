package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.PresenceActivityRequest;
import cn.timothy.blog.api.dto.PresenceActivityResponse;
import cn.timothy.blog.api.dto.PresenceStatusResponse;
import cn.timothy.blog.api.dto.PresenceStatusUpdateRequest;
import cn.timothy.blog.config.BlogPresenceProperties;
import cn.timothy.blog.domain.PresenceActivity;
import cn.timothy.blog.domain.PresenceStatusSnapshot;
import cn.timothy.blog.domain.PresenceViewerHeartbeat;
import cn.timothy.blog.repository.PresenceStatusSnapshotRepository;
import cn.timothy.blog.repository.PresenceViewerHeartbeatRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PresenceService {

    private static final long SNAPSHOT_ID = 1L;
    private static final Duration RECENT_ACTIVITY_WINDOW = Duration.ofHours(24);

    private final PresenceStatusSnapshotRepository snapshotRepository;
    private final PresenceViewerHeartbeatRepository viewerRepository;
    private final BlogPresenceProperties properties;
    private final ActivityJournal journal;

    public PresenceService(
        PresenceStatusSnapshotRepository snapshotRepository,
        PresenceViewerHeartbeatRepository viewerRepository,
        BlogPresenceProperties properties,
        ActivityJournal journal
    ) {
        this.snapshotRepository = snapshotRepository;
        this.viewerRepository = viewerRepository;
        this.properties = properties;
        this.journal = journal;
    }

    @Transactional
    public PresenceStatusResponse getStatus() {
        LocalDateTime now = LocalDateTime.now();
        viewerRepository.deleteByLastSeenAtBefore(viewerCutoff(now));
        return snapshotRepository.findWithActivitiesById(SNAPSHOT_ID)
            .map(snapshot -> toResponse(snapshot, now))
            .orElseGet(() -> new PresenceStatusResponse(false, null, List.of(), viewerCount(now)));
    }

    @Transactional
    public PresenceStatusResponse updateStatus(PresenceStatusUpdateRequest request) {
        LocalDateTime now = LocalDateTime.now();
        PresenceStatusSnapshot snapshot = snapshotRepository.findWithActivitiesById(SNAPSHOT_ID)
            .orElseGet(this::newSnapshot);
        List<PresenceActivity> next = toActivities(request.activities());
        // Only explicit consent can expose a track alongside a foreground application.
        snapshot.setShareMusic(Boolean.TRUE.equals(request.shareMusic()));
        if (Boolean.FALSE.equals(request.shareMusic())) {
            next.removeIf(a -> isMusic(a.getType()));
        }
        next.stream().filter(a -> !isMusic(a.getType())).findFirst()
            .ifPresent(a -> journal.record(a.getType()));
        boolean continuous = isOnline(snapshot, now);
        for (PresenceActivity activity : next) {
            // Only uninterrupted heartbeats for the same application or track count.
            LocalDateTime start = continuous ? snapshot.getActivities().stream()
                .filter(previous -> previous.getType().equals(activity.getType())
                    && Objects.equals(previous.getDetail(), activity.getDetail()))
                .map(PresenceActivity::getStartedAt)
                .filter(Objects::nonNull)
                .findFirst().orElse(now) : now;
            activity.setStartedAt(start);
        }
        snapshot.setLastSeenAt(now);
        snapshot.replaceActivities(next);
        return toResponse(snapshotRepository.save(snapshot), now);
    }

    @Transactional
    public PresenceStatusResponse recordViewer(String visitorId) {
        LocalDateTime now = LocalDateTime.now();
        String normalizedVisitorId = normalizeVisitorId(visitorId);
        PresenceViewerHeartbeat heartbeat = viewerRepository.findById(normalizedVisitorId)
            .orElseGet(PresenceViewerHeartbeat::new);
        heartbeat.setVisitorId(normalizedVisitorId);
        heartbeat.setLastSeenAt(now);
        viewerRepository.save(heartbeat);
        viewerRepository.deleteByLastSeenAtBefore(viewerCutoff(now));
        return getStatus();
    }

    private PresenceStatusSnapshot newSnapshot() {
        PresenceStatusSnapshot snapshot = new PresenceStatusSnapshot();
        snapshot.setId(SNAPSHOT_ID);
        return snapshot;
    }

    private List<PresenceActivity> toActivities(List<PresenceActivityRequest> requests) {
        List<PresenceActivityRequest> safeRequests = requests == null ? List.of() : requests;
        List<PresenceActivity> activities = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        int order = 0;

        for (PresenceActivityRequest request : safeRequests) {
            Optional<PresenceActivity> activity = toActivity(request, order);
            if (activity.isEmpty()) {
                continue;
            }
            PresenceActivity next = activity.get();
            String key = next.getType() + "::" + (next.getDetail() == null ? "" : next.getDetail());
            if (seen.add(key)) {
                activities.add(next);
                order++;
            }
            if (activities.size() >= properties.getMaxActivities()) {
                break;
            }
        }
        return activities;
    }

    private Optional<PresenceActivity> toActivity(PresenceActivityRequest request, int sortOrder) {
        if (request == null) {
            return Optional.empty();
        }
        String type = normalizeType(request.type());
        BlogPresenceProperties.ActivityDefinition definition = properties.getActivities().get(type);
        if (definition == null || definition.getLabel() == null) {
            return Optional.empty();
        }

        String detail = definition.getDetailPrefix() == null ? null : sanitizeDetail(request.detail());
        PresenceActivity activity = new PresenceActivity();
        activity.setType(type);
        activity.setDetail(detail);
        if (definition.isMusic() && request.artwork() != null && request.artwork().startsWith("/9j/")
                && request.artwork().matches("[A-Za-z0-9+/]+={0,2}")) {
            activity.setArtwork(request.artwork());
        }
        activity.setLabel(detail == null ? definition.getLabel() : definition.getDetailPrefix() + detail);
        activity.setSortOrder(sortOrder);
        return Optional.of(activity);
    }

    private boolean isMusic(String type) {
        BlogPresenceProperties.ActivityDefinition definition = properties.getActivities().get(type);
        return definition != null && definition.isMusic();
    }

    private boolean isOnline(PresenceStatusSnapshot snapshot, LocalDateTime now) {
        return snapshot.getLastSeenAt() != null
            && !snapshot.getLastSeenAt().isBefore(now.minusMinutes(properties.getOfflineThresholdMinutes()));
    }

    private PresenceStatusResponse toResponse(PresenceStatusSnapshot snapshot, LocalDateTime now) {
        boolean online = isOnline(snapshot, now);
        boolean hasRecentActivity = snapshot.getLastSeenAt() != null
            && !snapshot.getLastSeenAt().isBefore(now.minus(RECENT_ACTIVITY_WINDOW));
        List<PresenceActivityResponse> activities = new ArrayList<>();
        if (online || hasRecentActivity) {
            var ordered = snapshot.getActivities().stream()
                .sorted(Comparator.comparingInt(PresenceActivity::getSortOrder)).toList();
            ordered.stream().filter(a -> !isMusic(a.getType())).findFirst()
                .ifPresent(a -> activities.add(toActivityResponse(a, snapshot.getLastSeenAt())));
            if ((online && snapshot.isShareMusic()) || activities.isEmpty()) {
                ordered.stream().filter(a -> isMusic(a.getType())).findFirst()
                    .ifPresent(a -> activities.add(toActivityResponse(a, snapshot.getLastSeenAt())));
            }
        }
        return new PresenceStatusResponse(online, snapshot.getLastSeenAt(), activities, viewerCount(now));
    }

    private PresenceActivityResponse toActivityResponse(PresenceActivity activity, LocalDateTime lastSeen) {
        long minutes = activity.getStartedAt() == null ? 0
            : Math.max(0, Duration.between(activity.getStartedAt(), lastSeen).toMinutes());
        return new PresenceActivityResponse(activity.getType(), activity.getLabel(), activity.getDetail(),
            isMusic(activity.getType()), minutes, activity.getArtwork());
    }

    private long viewerCount(LocalDateTime now) {
        return viewerRepository.countByLastSeenAtAfter(viewerCutoff(now));
    }

    private LocalDateTime viewerCutoff(LocalDateTime now) {
        return now.minusMinutes(properties.getViewerWindowMinutes());
    }

    private String normalizeType(String value) {
        return value == null
            ? ""
            : value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    }

    private String sanitizeDetail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String sanitized = value
            .replaceAll("[\\r\\n\\t]+", " ")
            .replaceAll("[\\\\/<>]+", " ")
            .trim();
        if (sanitized.isBlank()) {
            return null;
        }
        return sanitized.length() > 80 ? sanitized.substring(0, 80) : sanitized;
    }

    private String normalizeVisitorId(String visitorId) {
        String normalized = visitorId == null ? "" : visitorId.trim();
        if (normalized.isBlank()) {
            throw BlogException.badRequest("visitorId 不能为空");
        }
        return normalized.length() > 96 ? normalized.substring(0, 96) : normalized;
    }
}
