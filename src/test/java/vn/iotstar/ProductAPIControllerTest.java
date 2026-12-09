package vn.iotstar;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import vn.iotstar.entity.Category;
import vn.iotstar.entity.Product;
import vn.iotstar.repository.CategoryRepository;
import vn.iotstar.repository.ProductRepository;

@SpringBootTest
@AutoConfigureMockMvc
class ProductAPIControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    private Category savedCategory;

    @BeforeEach
    void setup() {
        productRepository.deleteAll();
        categoryRepository.deleteAll();

        Category category = new Category();
        category.setCategoryName("Electronics");
        savedCategory = categoryRepository.save(category);
    }

    @Test
    void testCrudProductFlow() throws Exception {
        MockMultipartFile imageFile = new MockMultipartFile(
                "imageFile", "laptop.png", "image/png", "product-image-bytes".getBytes());
        MockMultipartFile newImageFile = new MockMultipartFile(
                "imageFile", "laptop2.png", "image/png", "new-product-image-bytes".getBytes());

        // 1. Validation: missing/blank fields or non-existent categoryId
        mockMvc.perform(multipart("/api/product/addProduct")
                        .param("productName", "   ")
                        .param("unitPrice", "1000")
                        .param("discount", "5")
                        .param("description", "Desc")
                        .param("categoryId", savedCategory.getCategoryId().toString())
                        .param("quantity", "10")
                        .param("status", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        mockMvc.perform(multipart("/api/product/addProduct")
                        .param("productName", "Unknown Cat Product")
                        .param("unitPrice", "1000")
                        .param("discount", "5")
                        .param("description", "Desc")
                        .param("categoryId", "999999")
                        .param("quantity", "10")
                        .param("status", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // 2. Add Product with image and category
        mockMvc.perform(multipart("/api/product/addProduct")
                        .file(imageFile)
                        .param("productName", "Laptop Pro")
                        .param("unitPrice", "25000000")
                        .param("discount", "10")
                        .param("description", "High performance laptop")
                        .param("categoryId", savedCategory.getCategoryId().toString())
                        .param("quantity", "5")
                        .param("status", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Thêm Thành công"))
                .andExpect(jsonPath("$.body.productName").value("Laptop Pro"))
                .andExpect(jsonPath("$.body.category.categoryId").value(savedCategory.getCategoryId()));

        // 3. Duplicate name rejected
        mockMvc.perform(multipart("/api/product/addProduct")
                        .param("productName", "Laptop Pro")
                        .param("unitPrice", "25000000")
                        .param("discount", "0")
                        .param("description", "Duplicate")
                        .param("categoryId", savedCategory.getCategoryId().toString())
                        .param("quantity", "1")
                        .param("status", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // 4. Get All & Search Paginated
        mockMvc.perform(get("/api/product"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body", hasSize(1)))
                .andExpect(jsonPath("$.body[0].category.categoryName").value("Electronics"));

        mockMvc.perform(get("/api/product/search")
                        .param("name", "Laptop")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.content", hasSize(1)));

        Product saved = productRepository.findByProductName("Laptop Pro").orElseThrow();
        Long productId = saved.getProductId();
        String originalImage = saved.getImages();

        mockMvc.perform(get("/uploads/" + originalImage))
                .andExpect(status().isOk());

        // 5. Get Single Product (200 & 404)
        mockMvc.perform(post("/api/product/getProduct")
                        .param("id", productId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.productId").value(productId));

        mockMvc.perform(post("/api/product/getProduct")
                        .param("id", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(false));

        // 6. Update Product without new image preserves old image
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                        .param("productId", productId.toString())
                        .param("productName", "Laptop Pro M3")
                        .param("unitPrice", "27000000")
                        .param("discount", "5")
                        .param("description", "Updated description")
                        .param("categoryId", savedCategory.getCategoryId().toString())
                        .param("quantity", "8")
                        .param("status", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Cập nhật Thành công"))
                .andExpect(jsonPath("$.body.images").value(originalImage));

        // 7. Update Product with new image deletes old image and serves new image
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/product/updateProduct")
                        .file(newImageFile)
                        .param("productId", productId.toString())
                        .param("productName", "Laptop Pro M3 Max")
                        .param("unitPrice", "30000000")
                        .param("discount", "0")
                        .param("description", "Updated with new image")
                        .param("categoryId", savedCategory.getCategoryId().toString())
                        .param("quantity", "3")
                        .param("status", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        String updatedImage = productRepository.findById(productId).orElseThrow().getImages();
        mockMvc.perform(get("/uploads/" + originalImage))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/uploads/" + updatedImage))
                .andExpect(status().isOk());

        // 8. Delete Product removes record and deletes image file
        mockMvc.perform(delete("/api/product/deleteProduct")
                        .param("productId", productId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Xóa Thành công"));

        mockMvc.perform(get("/uploads/" + updatedImage))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/product/deleteProduct")
                        .param("productId", productId.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));
    }
}
