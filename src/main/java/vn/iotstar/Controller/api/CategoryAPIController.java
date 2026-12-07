package vn.iotstar.Controller.api;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import vn.iotstar.entity.Category;
import vn.iotstar.model.Response;
import vn.iotstar.service.ICategoryService;
import vn.iotstar.service.IStorageService;

@Validated
@RestController
@RequestMapping(path = "/api/category")
@Tag(name = "category-api-controller", description = "CRUD API quản lý danh mục (Category)")
public class CategoryAPIController {
    private final ICategoryService categoryService;
    private final IStorageService storageService;

    public CategoryAPIController(ICategoryService categoryService, IStorageService storageService) {
        this.categoryService = categoryService;
        this.storageService = storageService;
    }

    @Operation(summary = "Lấy tất cả Category", description = "Trả về danh sách toàn bộ danh mục trong hệ thống")
    @GetMapping
    public ResponseEntity<Response> getAllCategory() {
        return new ResponseEntity<>(new Response(true, "Thành công", categoryService.findAll()), HttpStatus.OK);
    }

    @Operation(summary = "Tìm kiếm và phân trang Category", description = "Tìm kiếm Category theo tên (tùy chọn) kèm phân trang")
    @GetMapping(path = "/search")
    public ResponseEntity<Response> searchCategory(
            @Parameter(description = "Từ khóa tên Category") @RequestParam(value = "name", defaultValue = "") String name,
            @Parameter(description = "Trang bắt đầu từ 0") @RequestParam(value = "page", defaultValue = "0") int page,
            @Parameter(description = "Số phần tử mỗi trang") @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<Category> result = categoryService.findByCategoryNameContaining(
                name.trim(), PageRequest.of(Math.max(page, 0), Math.max(size, 1), Sort.by("categoryId").ascending()));
        return new ResponseEntity<>(new Response(true, "Thành công", result), HttpStatus.OK);
    }

    @Operation(summary = "Lấy thông tin 1 Category theo ID")
    @PostMapping(path = "/getCategory")
    public ResponseEntity<Response> getCategory(
            @Parameter(description = "ID của Category", required = true)
            @NotNull(message = "id không được để trống") @RequestParam("id") Long id) {
        Optional<Category> category = categoryService.findById(id);
        if (category.isPresent()) {
            return new ResponseEntity<>(new Response(true, "Thành công", category.get()), HttpStatus.OK);
        }
        return new ResponseEntity<>(new Response(false, "Thất bại", null), HttpStatus.NOT_FOUND);
    }

    @Operation(summary = "Thêm mới Category", description = "Tạo Category mới kèm upload file ảnh icon (tùy chọn)")
    @PostMapping(path = "/addCategory", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> addCategory(
            @Parameter(description = "Tên Category", required = true)
            @NotBlank(message = "Tên Category không được để trống") @RequestParam("categoryName") String categoryName,
            @Parameter(description = "File ảnh icon")
            @RequestParam(value = "icon", required = false) MultipartFile icon) {
        String trimmedName = categoryName.trim();
        Optional<Category> optCategory = categoryService.findByCategoryName(trimmedName);
        if (optCategory.isPresent()) {
            return new ResponseEntity<>(
                    new Response(false, "Loại sản phẩm này đã tồn tại trong hệ thống", optCategory.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Category category = new Category();
        if (icon != null && !icon.isEmpty()) {
            category.setIcon(saveIconFile(icon));
        }
        category.setCategoryName(trimmedName);
        categoryService.save(category);
        return new ResponseEntity<>(new Response(true, "Thêm Thành công", category), HttpStatus.OK);
    }

    @Operation(summary = "Cập nhật Category", description = "Cập nhật tên và/hoặc ảnh icon của Category theo categoryId")
    @PutMapping(path = "/updateCategory", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> updateCategory(
            @Parameter(description = "ID của Category cần cập nhật", required = true)
            @NotNull(message = "categoryId không được để trống") @RequestParam("categoryId") Long categoryId,
            @Parameter(description = "Tên Category mới", required = true)
            @NotBlank(message = "Tên Category không được để trống") @RequestParam("categoryName") String categoryName,
            @Parameter(description = "File ảnh icon mới (bỏ trống nếu giữ ảnh cũ)")
            @RequestParam(value = "icon", required = false) MultipartFile icon) {
        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Category", null), HttpStatus.BAD_REQUEST);
        }

        String trimmedName = categoryName.trim();
        Optional<Category> duplicate = categoryService.findByCategoryName(trimmedName);
        if (duplicate.isPresent() && !duplicate.get().getCategoryId().equals(categoryId)) {
            return new ResponseEntity<>(
                    new Response(false, "Loại sản phẩm này đã tồn tại trong hệ thống", duplicate.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Category category = optCategory.get();
        if (icon != null && !icon.isEmpty()) {
            String oldIcon = category.getIcon();
            category.setIcon(saveIconFile(icon));
            deleteIconSilently(oldIcon);
        }
        category.setCategoryName(trimmedName);
        categoryService.save(category);
        return new ResponseEntity<>(new Response(true, "Cập nhật Thành công", category), HttpStatus.OK);
    }

    @Operation(summary = "Xóa Category theo ID")
    @DeleteMapping(path = "/deleteCategory")
    public ResponseEntity<Response> deleteCategory(
            @Parameter(description = "ID của Category cần xóa", required = true)
            @NotNull(message = "categoryId không được để trống") @RequestParam("categoryId") Long categoryId) {
        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Category", null), HttpStatus.BAD_REQUEST);
        }
        Category category = optCategory.get();
        String oldIcon = category.getIcon();
        categoryService.delete(category);
        deleteIconSilently(oldIcon);
        return new ResponseEntity<>(new Response(true, "Xóa Thành công", category), HttpStatus.OK);
    }

    private String saveIconFile(MultipartFile icon) {
        String uuid = UUID.randomUUID().toString();
        String filename = storageService.getSorageFilename(icon, uuid);
        storageService.store(icon, filename);
        return filename;
    }

    private void deleteIconSilently(String filename) {
        if (filename == null || filename.isBlank()) {
            return;
        }
        try {
            storageService.delete(filename);
        } catch (Exception ignored) {
            // Không chặn thao tác CRUD nếu file cũ đã bị xóa trước đó
        }
    }
}
