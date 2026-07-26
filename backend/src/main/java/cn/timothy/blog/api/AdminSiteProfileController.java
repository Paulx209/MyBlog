package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.SiteProfileRequest;
import cn.timothy.blog.api.dto.SiteProfileResponse;
import cn.timothy.blog.service.BlogAdminService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/site-profile")
public class AdminSiteProfileController {

    private final BlogAdminService adminService;

    public AdminSiteProfileController(BlogAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    SiteProfileResponse get() {
        return adminService.getSiteProfile();
    }

    @PutMapping
    SiteProfileResponse update(@Valid @RequestBody SiteProfileRequest request) {
        return adminService.updateSiteProfile(request);
    }
}
