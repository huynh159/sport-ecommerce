package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.Category;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.CategoryRepository;
import com.smart.sport.repository.ProductRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    public List<Map<String, Object>> list() {
        return categories.findAllByOrderByIdDesc().stream().map(Views::category).toList();
    }

    public Map<String, Object> create(Body body) {
        return save(new Category(), body);
    }

    public Map<String, Object> update(Integer id, Body body) {
        requireName(body);
        return save(find(id), body);
    }

    public void delete(Integer id) {
        find(id);
        long count = products.countByCategoryId(id);
        if (count > 0) {
            throw new ApiException(400, "Không thể xóa vì danh mục này đang chứa " + count
                    + " sản phẩm. Hãy đổi danh mục cho các sản phẩm đó trước.");
        }
        categories.deleteById(id);
    }

    private Map<String, Object> save(Category category, Body body) {
        category.setName(requireName(body));
        if (body.has("description")) {
            category.setDescription(body.string("description"));
        }
        return Views.category(categories.save(category));
    }

    private static String requireName(Body body) {
        String name = body.text("name");
        if (name == null) {
            throw new ApiException(400, "Tên danh mục là bắt buộc");
        }
        return name;
    }

    private Category find(Integer id) {
        return categories.findById(id).orElseThrow(() -> new ApiException(404, "Không tìm thấy danh mục"));
    }
}
