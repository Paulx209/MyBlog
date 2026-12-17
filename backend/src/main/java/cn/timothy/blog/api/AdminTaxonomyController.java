package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.CategoryRequest;
import cn.timothy.blog.api.dto.CategoryResponse;
import cn.timothy.blog.service.BlogAdminService;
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
@RequestMapping("/api/admin")
public class AdminTaxonomyController {

    private final BlogAdminService adminService;

    public AdminTaxonomyController(BlogAdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/categories")
    List<CategoryResponse> categories() {
        return adminService.listCategories();
    }

    @PostMapping("/categories")
    CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return adminService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    CategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return adminService.updateCategory(id, request);
    }

    @DeleteMapping("/categories/{id}")
    void deleteCategory(@PathVariable Long id) {
        adminService.deleteCategory(id);
    }
}
