package com.smart.sport.service;

import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.Product;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.ProductRepository;
import java.util.Collection;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Giu va hoan ton kho. Luon chay trong transaction cua noi goi va khoa dong san pham truoc khi sua. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class StockService {

    private final ProductRepository products;

    public StockService(ProductRepository products) {
        this.products = products;
    }

    public Map<Integer, Product> lock(Collection<Integer> productIds) {
        return products.lockAll(new TreeSet<>(productIds)).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    /** San pham phai duoc khoa bang lock() tu truoc. */
    public void reserve(Product product, OrderItem item) {
        checkAvailable(product, item);
        Variations.of(product).changeStock(item.getColor(), item.getSize(), -item.getQuantity());
    }

    /** Don phai dang bi khoa de khong hoan hai lan. */
    public void restore(Order order) {
        Map<Integer, Product> locked = lock(order.getOrderItems().stream().map(OrderItem::getProductId).toList());
        for (OrderItem item : order.getOrderItems()) {
            Product product = locked.get(item.getProductId());
            if (product != null) {
                Variations.of(product).changeStock(item.getColor(), item.getSize(), item.getQuantity());
            }
        }
    }

    /** Kiem tra dat duoc hay khong ma khong giu hang. */
    static void checkAvailable(Product product, OrderItem item) {
        if (!"ACTIVE".equals(product.getStatus())) {
            throw new ApiException(409, "Sản phẩm " + product.getName() + " hiện không còn bán");
        }
        Variations variations = Variations.of(product);
        if (variations.isMissing(item.getColor(), item.getSize())) {
            throw new ApiException(400, "Vui lòng chọn phân loại hợp lệ cho " + product.getName());
        }
        int left = variations.available(item.getColor(), item.getSize());
        if (left < item.getQuantity()) {
            throw new ApiException(409, left <= 0 ? "Sản phẩm " + product.getName() + " đã hết hàng"
                    : "Sản phẩm %s chỉ còn %d".formatted(product.getName(), left));
        }
    }
}
