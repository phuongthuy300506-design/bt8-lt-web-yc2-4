package vn.iotstar.Controller.api;

import java.util.Date;
import java.util.Optional;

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
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import vn.iotstar.entity.Category;
import vn.iotstar.entity.Product;
import vn.iotstar.model.Response;
import vn.iotstar.service.ICategoryService;
import vn.iotstar.service.IProductService;
import vn.iotstar.service.IStorageService;

@Validated
@RestController
@RequestMapping(path = "/api/product")
@Tag(name = "product-api-controller", description = "CRUD API quản lý sản phẩm (Product)")
public class ProductAPIController {
    private final IProductService productService;
    private final ICategoryService categoryService;
    private final IStorageService storageService;

    public ProductAPIController(
            IProductService productService,
            ICategoryService categoryService,
            IStorageService storageService) {
        this.productService = productService;
        this.categoryService = categoryService;
        this.storageService = storageService;
    }

    @Operation(summary = "Lấy tất cả Product", description = "Trả về danh sách toàn bộ sản phẩm trong hệ thống")
    @GetMapping
    public ResponseEntity<Response> getAllProduct() {
        return new ResponseEntity<>(new Response(true, "Thành công", productService.findAll()), HttpStatus.OK);
    }

    @Operation(summary = "Tìm kiếm và phân trang Product", description = "Tìm kiếm Product theo tên kèm phân trang")
    @GetMapping(path = "/search")
    public ResponseEntity<Response> searchProduct(
            @Parameter(description = "Từ khóa tên sản phẩm") @RequestParam(value = "name", defaultValue = "") String name,
            @Parameter(description = "Trang bắt đầu từ 0") @RequestParam(value = "page", defaultValue = "0") int page,
            @Parameter(description = "Số phần tử mỗi trang") @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<Product> result = productService.findByProductNameContaining(
                name.trim(), PageRequest.of(Math.max(page, 0), Math.max(size, 1), Sort.by("productId").ascending()));
        return new ResponseEntity<>(new Response(true, "Thành công", result), HttpStatus.OK);
    }

    @Operation(summary = "Lấy thông tin 1 Product theo ID")
    @PostMapping(path = "/getProduct")
    public ResponseEntity<Response> getProduct(
            @Parameter(description = "ID của Product", required = true)
            @NotNull(message = "id không được để trống") @RequestParam("id") Long id) {
        Optional<Product> product = productService.findById(id);
        if (product.isPresent()) {
            return new ResponseEntity<>(new Response(true, "Thành công", product.get()), HttpStatus.OK);
        }
        return new ResponseEntity<>(new Response(false, "Thất bại", null), HttpStatus.NOT_FOUND);
    }

    @Operation(summary = "Thêm mới Product", description = "Tạo sản phẩm mới gắn với Category và upload ảnh (tùy chọn)")
    @PostMapping(path = "/addProduct", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> addProduct(
            @NotBlank(message = "Tên sản phẩm không được để trống") @RequestParam("productName") String productName,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            @NotNull(message = "Đơn giá không được để trống") @PositiveOrZero(message = "Đơn giá phải >= 0") @RequestParam("unitPrice") Double unitPrice,
            @PositiveOrZero(message = "Giảm giá phải >= 0") @RequestParam(value = "discount", defaultValue = "0") Double discount,
            @NotBlank(message = "Mô tả không được để trống") @RequestParam("description") String description,
            @NotNull(message = "categoryId không được để trống") @RequestParam("categoryId") Long categoryId,
            @NotNull(message = "Số lượng không được để trống") @Min(value = 0, message = "Số lượng phải >= 0") @RequestParam("quantity") Integer quantity,
            @NotNull(message = "Trạng thái không được để trống") @RequestParam("status") Short status) {
        String trimmedName = productName.trim();
        Optional<Product> optProduct = productService.findByProductName(trimmedName);
        if (optProduct.isPresent()) {
            return new ResponseEntity<>(
                    new Response(false, "Sản phẩm này đã tồn tại trong hệ thống", optProduct.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Category", null), HttpStatus.BAD_REQUEST);
        }

        Product product = new Product();
        populateProductFields(product, trimmedName, unitPrice, discount, description, quantity, status, optCategory.get());
        product.setCreateDate(new Date());
        if (imageFile != null && !imageFile.isEmpty()) {
            product.setImages(storageService.storeWithUuid(imageFile));
        }

        Product saved = productService.save(product);
        return new ResponseEntity<>(new Response(true, "Thêm Thành công", saved), HttpStatus.OK);
    }

    @Operation(summary = "Cập nhật Product", description = "Cập nhật thông tin sản phẩm và/hoặc ảnh mới theo productId")
    @PutMapping(path = "/updateProduct", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Response> updateProduct(
            @NotNull(message = "productId không được để trống") @RequestParam("productId") Long productId,
            @NotBlank(message = "Tên sản phẩm không được để trống") @RequestParam("productName") String productName,
            @RequestParam(value = "imageFile", required = false) MultipartFile imageFile,
            @NotNull(message = "Đơn giá không được để trống") @PositiveOrZero(message = "Đơn giá phải >= 0") @RequestParam("unitPrice") Double unitPrice,
            @PositiveOrZero(message = "Giảm giá phải >= 0") @RequestParam(value = "discount", defaultValue = "0") Double discount,
            @NotBlank(message = "Mô tả không được để trống") @RequestParam("description") String description,
            @NotNull(message = "categoryId không được để trống") @RequestParam("categoryId") Long categoryId,
            @NotNull(message = "Số lượng không được để trống") @Min(value = 0, message = "Số lượng phải >= 0") @RequestParam("quantity") Integer quantity,
            @NotNull(message = "Trạng thái không được để trống") @RequestParam("status") Short status) {
        Optional<Product> optProduct = productService.findById(productId);
        if (optProduct.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Product", null), HttpStatus.BAD_REQUEST);
        }

        String trimmedName = productName.trim();
        Optional<Product> duplicate = productService.findByProductName(trimmedName);
        if (duplicate.isPresent() && !duplicate.get().getProductId().equals(productId)) {
            return new ResponseEntity<>(
                    new Response(false, "Sản phẩm này đã tồn tại trong hệ thống", duplicate.get()),
                    HttpStatus.BAD_REQUEST);
        }

        Optional<Category> optCategory = categoryService.findById(categoryId);
        if (optCategory.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Category", null), HttpStatus.BAD_REQUEST);
        }

        Product product = optProduct.get();
        populateProductFields(product, trimmedName, unitPrice, discount, description, quantity, status, optCategory.get());
        if (product.getCreateDate() == null) {
            product.setCreateDate(new Date());
        }
        if (imageFile != null && !imageFile.isEmpty()) {
            String oldImage = product.getImages();
            product.setImages(storageService.storeWithUuid(imageFile));
            storageService.deleteQuietly(oldImage);
        }

        Product saved = productService.save(product);
        return new ResponseEntity<>(new Response(true, "Cập nhật Thành công", saved), HttpStatus.OK);
    }

    @Operation(summary = "Xóa Product theo ID")
    @DeleteMapping(path = "/deleteProduct")
    public ResponseEntity<Response> deleteProduct(
            @NotNull(message = "productId không được để trống") @RequestParam("productId") Long productId) {
        Optional<Product> optProduct = productService.findById(productId);
        if (optProduct.isEmpty()) {
            return new ResponseEntity<>(new Response(false, "Không tìm thấy Product", null), HttpStatus.BAD_REQUEST);
        }
        Product product = optProduct.get();
        String oldImage = product.getImages();
        productService.delete(product);
        storageService.deleteQuietly(oldImage);
        return new ResponseEntity<>(new Response(true, "Xóa Thành công", product), HttpStatus.OK);
    }

    private void populateProductFields(
            Product product,
            String productName,
            Double unitPrice,
            Double discount,
            String description,
            Integer quantity,
            Short status,
            Category category) {
        product.setProductName(productName);
        product.setUnitPrice(unitPrice);
        product.setDiscount(discount);
        product.setDescription(description.trim());
        product.setQuantity(quantity);
        product.setStatus(status);
        product.setCategory(category);
    }
}
