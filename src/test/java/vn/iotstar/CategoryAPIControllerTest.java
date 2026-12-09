package vn.iotstar;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import vn.iotstar.entity.Category;
import vn.iotstar.repository.CategoryRepository;
import vn.iotstar.repository.ProductRepository;

@SpringBootTest
@AutoConfigureMockMvc
class CategoryAPIControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void cleanDb() {
        productRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void testCrudCategoryFlow() throws Exception {
        MockMultipartFile iconFile = new MockMultipartFile(
                "icon", "phone.png", "image/png", "dummy-image-bytes".getBytes());
        MockMultipartFile updatedIconFile = new MockMultipartFile(
                "icon", "phone2.png", "image/png", "updated-image-bytes".getBytes());

        // 1. Validation: blank categoryName returns Response JSON with 400
        mockMvc.perform(multipart("/api/category/addCategory")
                        .param("categoryName", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // 2. Add Category
        mockMvc.perform(multipart("/api/category/addCategory")
                        .file(iconFile)
                        .param("categoryName", "Smartphones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Thêm Thành công"))
                .andExpect(jsonPath("$.body.categoryName").value("Smartphones"));

        mockMvc.perform(multipart("/api/category/addCategory")
                        .param("categoryName", "Laptops"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        // 3. Duplicate Add returns 400
        mockMvc.perform(multipart("/api/category/addCategory")
                        .file(iconFile)
                        .param("categoryName", "Smartphones"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // 4. Get All Categories & Search Paginated
        mockMvc.perform(get("/api/category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body", hasSize(2)));

        mockMvc.perform(get("/api/category/search")
                        .param("name", "Smart")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.content", hasSize(1)))
                .andExpect(jsonPath("$.body.content[0].categoryName").value("Smartphones"));

        Category saved = categoryRepository.findByCategoryName("Smartphones").orElseThrow();
        Long id = saved.getCategoryId();
        String originalIcon = saved.getIcon();

        // 5. Uploaded icon is served under /uploads/**
        mockMvc.perform(get("/uploads/" + originalIcon))
                .andExpect(status().isOk());

        // 6. Get Single Category (found and not found)
        mockMvc.perform(post("/api/category/getCategory")
                        .param("id", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.body.categoryId").value(id));

        mockMvc.perform(post("/api/category/getCategory")
                        .param("id", "999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(false));

        // 7. Update Category conflict with another existing name returns 400
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/category/updateCategory")
                        .param("categoryId", id.toString())
                        .param("categoryName", "Laptops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));

        // 8. Update Category without uploading a new icon preserves old icon
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/category/updateCategory")
                        .param("categoryId", id.toString())
                        .param("categoryName", "Mobile Phones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Cập nhật Thành công"))
                .andExpect(jsonPath("$.body.categoryName").value("Mobile Phones"))
                .andExpect(jsonPath("$.body.icon").value(originalIcon));

        // 9. Update Category with new icon deletes old icon and serves new icon
        mockMvc.perform(multipart(HttpMethod.PUT, "/api/category/updateCategory")
                        .file(updatedIconFile)
                        .param("categoryId", id.toString())
                        .param("categoryName", "Mobile Devices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        String newIcon = categoryRepository.findById(id).orElseThrow().getIcon();
        mockMvc.perform(get("/uploads/" + originalIcon))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/uploads/" + newIcon))
                .andExpect(status().isOk());

        // 10. Delete Category removes record and deletes icon file
        mockMvc.perform(delete("/api/category/deleteCategory")
                        .param("categoryId", id.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Xóa Thành công"));

        mockMvc.perform(get("/uploads/" + newIcon))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/category/deleteCategory")
                        .param("categoryId", id.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false));
    }

    @Test
    void testSwagger3AndUiEndpointsAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/category']").exists())
                .andExpect(jsonPath("$.paths['/api/category/search']").exists())
                .andExpect(jsonPath("$.paths['/api/category/getCategory']").exists())
                .andExpect(jsonPath("$.paths['/api/category/addCategory']").exists())
                .andExpect(jsonPath("$.paths['/api/category/updateCategory']").exists())
                .andExpect(jsonPath("$.paths['/api/category/deleteCategory']").exists())
                .andExpect(jsonPath("$.paths['/api/product']").exists())
                .andExpect(jsonPath("$.paths['/api/product/search']").exists())
                .andExpect(jsonPath("$.paths['/api/product/getProduct']").exists())
                .andExpect(jsonPath("$.paths['/api/product/addProduct']").exists())
                .andExpect(jsonPath("$.paths['/api/product/updateProduct']").exists())
                .andExpect(jsonPath("$.paths['/api/product/deleteProduct']").exists());

        mockMvc.perform(get("/webjars/jquery/3.6.4/jquery.min.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/webjars/bootstrap/5.3.2/css/bootstrap.min.css"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/webjars/bootstrap/5.3.2/js/bootstrap.bundle.min.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));

        String html = mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("Quản lý Category"));
        assertTrue(html.contains("id=\"createCategoryModal\""));
        assertTrue(html.contains("id=\"updateCategoryModal\""));
        assertTrue(html.contains("id=\"createProductModal\""));
        assertTrue(html.contains("id=\"updateProductModal\""));
    }
}
