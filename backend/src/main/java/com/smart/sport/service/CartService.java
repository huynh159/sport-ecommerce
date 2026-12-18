package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.CartItem;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.Product;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.CartItemRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.service.PricingService.PricedLine;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

    private final CartItemRepository items;
    private final ProductRepository products;
    private final PricingService pricing;

    public CartService(CartItemRepository items, ProductRepository products, PricingService pricing) {
        this.pricing = pricing;
        this.items = items;
        this.products = products;
    }

    /** Tu cap nhat gia theo gia moi nhat (ke ca flash sale). Dong het hang van hien nhung available = false. */
    @Transactional
    public List<Map<String, Object>> list(Integer userId) {
        return items.findByUserIdOrderById(userId).stream().map(item -> {
            Product product = item.getProduct();
            PricedLine line = price(item, product);
            Double oldPrice = item.getPrice();
            Double price = line.item().getPrice();
            boolean changed = !price.equals(oldPrice);
            item.setPrice(price);

            Map<String, Object> view = Views.cartItem(item);
            Map<String, Object> productView = Views.product(product);
            productView.put("images", Views.images(product));
            view.put("product", productView);
            if (changed) {
                view.put("oldPrice", oldPrice);
            }
            view.put("priceChanged", changed);
            view.put("regularPrice", line.regularPrice());
            view.put("isFlashSale", line.item().getFlashSaleItemId() != null);
            view.put("note", line.note());
            int stock = availableStock(product, item.getColor(), item.getSize());
            view.put("availableStock", stock);
            view.put("available", stock >= item.getQuantity());
            return view;
        }).toList();
    }

    /** Them trung san pham va phan loai thi cong don vao dong cu. */
    @Transactional
    public Map<String, Object> add(Integer userId, Body body) {
        Integer productId = body.integer("productId");
        Product product = productId == null ? null : products.findById(productId).orElse(null);
        if (product == null) {
            throw new ApiException(404, "Sản phẩm không tồn tại");
        }
        int quantity = body.integer("quantity") == null ? 1 : body.integer("quantity");
        if (quantity < 1) {
            throw new ApiException(400, "Số lượng phải lớn hơn 0");
        }
        String color = body.string("color");
        String size = body.string("size");
        CartItem item = items.findByUserIdAndProductIdOrderById(userId, productId).stream()
                .filter(i -> same(i.getColor(), color) && same(i.getSize(), size)).findFirst()
                .orElseGet(() -> {
                    CartItem created = new CartItem();
                    created.setUserId(userId);
                    created.setProductId(productId);
                    created.setColor(color);
                    created.setSize(size);
                    created.setQuantity(0);
                    return created;
                });
        long total = (long) item.getQuantity() + quantity;
        checkStock(product, color, size, total);
        item.setQuantity((int) total);
        item.setPrice(price(item, product).item().getPrice());
        return Views.cartItem(items.save(item));
    }

    @Transactional
    public Map<String, Object> changeQuantity(Integer id, Integer userId, int quantity) {
        CartItem item = find(id, userId);
        if (quantity < 1) {
            throw new ApiException(400, "Số lượng phải lớn hơn 0");
        }
        // Luon cho giam so luong, ke ca khi kho con it hon so dang co trong gio
        if (quantity > item.getQuantity()) {
            checkStock(item.getProduct(), item.getColor(), item.getSize(), quantity);
        }
        item.setQuantity(quantity);
        return Views.cartItem(item);
    }

    /** Tinh rieng tung dong vi khach co the chi chon mua mot so dong trong gio. */
    private PricedLine price(CartItem item, Product product) {
        OrderItem line = new OrderItem();
        line.setProductId(item.getProductId());
        line.setQuantity(item.getQuantity());
        line.setColor(item.getColor());
        line.setSize(item.getSize());
        return pricing.price(item.getUserId(), List.of(line), Map.of(product.getId(), product)).getFirst();
    }

    private static void checkStock(Product product, String color, String size, long quantity) {
        if (Variations.of(product).isMissing(color, size)) {
            throw new ApiException(400, "Vui lòng chọn phân loại hợp lệ");
        }
        int stock = availableStock(product, color, size);
        if (stock < quantity) {
            throw new ApiException(400, stock == 0 ? "Sản phẩm đã hết hàng"
                    : "Chỉ còn " + stock + " sản phẩm trong kho");
        }
    }

    private static int availableStock(Product product, String color, String size) {
        Variations variations = Variations.of(product);
        return "ACTIVE".equals(product.getStatus()) && !variations.isMissing(color, size)
                ? Math.max(0, variations.available(color, size)) : 0;
    }

    private static boolean same(String a, String b) {
        return Objects.equals(a == null ? "" : a, b == null ? "" : b);
    }

    @Transactional
    public void remove(Integer id, Integer userId) {
        items.delete(find(id, userId));
    }

    @Transactional
    public void clear(Integer userId) {
        items.deleteByUserId(userId);
    }

    private CartItem find(Integer id, Integer userId) {
        return items.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm trong giỏ hàng"));
    }
}
