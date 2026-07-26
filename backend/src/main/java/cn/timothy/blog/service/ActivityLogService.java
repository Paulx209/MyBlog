package cn.timothy.blog.service;

import cn.timothy.blog.api.dto.ActivityLogResponse;
import cn.timothy.blog.domain.ActivityLog;
import cn.timothy.blog.repository.ActivityLogRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public void record(String actionType, String targetType, Long targetId, String title, String summary) {
        ActivityLog log = new ActivityLog();
        log.setActionType(trim(actionType, 48));
        log.setTargetType(trim(targetType, 48));
        log.setTargetId(targetId);
        log.setTitle(trim(title, 220));
        log.setSummary(trim(summary, 500));
        activityLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<ActivityLogResponse> latest(int limit) {
        int size = Math.max(1, Math.min(limit, 20));
        return activityLogRepository.findByOrderByCreatedAtDesc(PageRequest.of(0, size)).stream()
            .map(this::toResponse)
            .toList();
    }

    private ActivityLogResponse toResponse(ActivityLog log) {
        return new ActivityLogResponse(
            log.getId(),
            log.getActionType(),
            log.getTargetType(),
            log.getTargetId(),
            log.getTitle(),
            log.getSummary(),
            log.getCreatedAt()
        );
    }

    private String trim(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
