package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.FlashSale;
import com.smart.sport.entity.FlashSaleItem;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.Product;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.FlashSaleItemRepository;
import com.smart.sport.repository.FlashSaleRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.util.Dates;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FlashSaleService {

    private final FlashSaleRepository sales;
    private final FlashSaleItemRepository items;
    private final ProductRepository products;

    public FlashSaleService(FlashSaleRepository sales, FlashSaleItemRepository items, ProductRepository products) {
        this.sales = sales;
        this.items = items;
        this.products = products;
    }

    /** Dot dang chay va cac dot sap toi cho trang chu. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> current() {
        return sales.findCurrentAndUpcoming(Instant.now(), Limit.of(5)).stream()
                .map(sale -> view(sale, sale.getItems().stream()
                        .filter(i -> "ACTIVE".equals(i.getProduct().getStatus())).toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        return sales.findAllByOrderByStartAtDesc().stream().map(sale -> view(sale, sale.getItems())).toList();
    }

    @Transactional
    public Map<String, Object> create(Body body) {
        FlashSale sale = new FlashSale();
        fill(sale, body);
        sales.saveAndFlush(sale);
        return view(sale, sale.getItems());
    }

    @Transactional
    public Map<String, Object> update(Integer id, Body body) {
        FlashSale sale = find(id);
        fill(sale, body);
        sales.flush();
        return view(sale, sale.getItems());
    }

    @Transactional
    public void delete(Integer id) {
        FlashSale sale = find(id);
        if (sale.getItems().stream().anyMatch(i -> i.getSold() > 0)) {
            throw new ApiException(409, "Flash sale đã có người mua, hãy tắt thay vì xóa");
        }
        sales.delete(sale);
    }

    /** Tru suat cho mot dong don hang da duoc tinh gia flash sale. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void take(OrderItem item) {
        if (item.getFlashSaleItemId() != null && items.take(item.getFlashSaleItemId(), item.getQuantity()) == 0) {
            throw new ApiException(409, "Suất Flash Sale vừa hết, vui lòng xem lại giá đơn hàng");
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void giveBack(Collection<OrderItem> orderItems) {
        for (OrderItem item : orderItems) {
            if (item.getFlashSaleItemId() != null) {
                items.giveBack(item.getFlashSaleItemId(), item.getQuantity());
            }
        }
    }

    private FlashSale find(Integer id) {
        return sales.findById(id).orElseThrow(() -> new ApiException(404, "Không tìm thấy flash sale"));
    }

    private void fill(FlashSale sale, Body body) {
        sales.lockSchedule();
        String name = body.has("name") ? body.text("name") : sale.getName();
        Instant start = body.text("startAt") == null ? sale.getStartAt() : Dates.parse(body.text("startAt"));
        Instant end = body.text("endAt") == null ? sale.getEndAt() : Dates.parse(body.text("endAt"));
        boolean active = body.has("isActive") ? Boolean.TRUE.equals(body.raw("isActive")) : sale.isActive();
        require(name != null && start != null && end != null, "Tên, giờ bắt đầu và giờ kết thúc là bắt buộc");
        require(end.isAfter(start), "Giờ kết thúc phải sau giờ bắt đầu");

        Map<Integer, Body> requested = null;
        if (body.has("items")) {
            requested = new LinkedHashMap<>();
            for (Body item : body.objects("items")) {
                Integer productId = item.integer("productId");
                require(productId != null, "Thiếu sản phẩm");
                require(requested.put(productId, item) == null, "Một sản phẩm chỉ được thêm một lần");
            }
        }
        Collection<Integer> productIds = requested != null ? requested.keySet()
                : sale.getItems().stream().map(FlashSaleItem::getProductId).toList();
        require(!productIds.isEmpty(), "Flash sale phải có ít nhất một sản phẩm");
        // Kiem tra trung lich truoc khi sua entity, tranh Hibernate ghi som du lieu chua hop le
        if (active) {
            checkOverlap(sale.getId() == null ? 0 : sale.getId(), productIds, start, end);
        }
        if (requested != null) {
            replaceItems(sale, requested);
        }
        sale.setName(name);
        sale.setStartAt(start);
        sale.setEndAt(end);
        sale.setActive(active);
    }

    /** Giu lai dong cu cua san pham van con trong danh sach de khong mat so da ban. */
    private void replaceItems(FlashSale sale, Map<Integer, Body> requested) {
        Map<Integer, Product> productById = products.findAllById(requested.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        sale.getItems().removeIf(item -> {
            boolean removed = !requested.containsKey(item.getProductId());
            require(!removed || item.getSold() == 0, "Không thể bỏ sản phẩm đã có người mua khỏi flash sale");
            return removed;
        });
        Map<Integer, FlashSaleItem> existing = sale.getItems().stream()
                .collect(Collectors.toMap(FlashSaleItem::getProductId, Function.identity()));
        requested.forEach((productId, request) -> {
            Product product = productById.get(productId);
            require(product != null, "Sản phẩm #" + productId + " không tồn tại");
            FlashSaleItem item = existing.get(productId);
            boolean isNew = item == null;
            if (isNew) {
                item = new FlashSaleItem();
                item.setFlashSale(sale);
                item.setProductId(productId);
                item.setProduct(product);
            }
            fill(item, request, product, isNew);
            if (isNew) {
                sale.getItems().add(item);
            }
        });
    }

    private static void fill(FlashSaleItem item, Body request, Product product, boolean isNew) {
        Double salePrice = request.decimal("salePrice");
        Integer quantity = request.integer("quantity");
        Integer limit = request.integer("perUserLimit");
        require(salePrice != null && salePrice > 0 && salePrice < product.currentPrice(),
                "Giá flash sale của " + product.getName() + " phải lớn hơn 0 và thấp hơn giá đang bán");
        require(quantity != null && quantity > 0, "Số suất của " + product.getName() + " phải lớn hơn 0");
        require(quantity >= item.getSold(), "%s đã bán %d suất, không thể giảm xuống thấp hơn"
                .formatted(product.getName(), item.getSold()));
        require(!isNew || quantity <= product.getStock(), "%s chỉ còn %d sản phẩm trong kho"
                .formatted(product.getName(), product.getStock()));
        require(limit == null || limit > 0, "Giới hạn mỗi khách phải lớn hơn 0");
        item.setSalePrice(salePrice);
        item.setQuantity(quantity);
        item.setPerUserLimit(limit);
    }

    private void checkOverlap(Integer saleId, Collection<Integer> productIds, Instant start, Instant end) {
        items.findOverlapping(productIds, saleId, start, end).stream().findFirst().ifPresent(i -> {
            throw new ApiException(409, "%s đã nằm trong flash sale \"%s\" cùng khung giờ"
                    .formatted(i.getProduct().getName(), i.getFlashSale().getName()));
        });
    }

    private static Map<String, Object> view(FlashSale sale, List<FlashSaleItem> saleItems) {
        Instant now = Instant.now();
        String state = !sale.isActive() ? "DISABLED" : !sale.getEndAt().isAfter(now) ? "ENDED"
                : sale.isRunning(now) ? "RUNNING" : "UPCOMING";
        return Views.map("id", sale.getId(), "name", sale.getName(), "startAt", sale.getStartAt(),
                "endAt", sale.getEndAt(), "isActive", sale.isActive(), "state", state,
                "items", saleItems.stream().map(FlashSaleService::view).toList());
    }

    private static Map<String, Object> view(FlashSaleItem i) {
        Product p = i.getProduct();
        return Views.map("id", i.getId(), "productId", i.getProductId(), "salePrice", i.getSalePrice(),
                "quantity", i.getQuantity(), "sold", i.getSold(), "remaining", i.remaining(),
                "perUserLimit", i.getPerUserLimit(),
                "product", Views.map("id", p.getId(), "name", p.getName(), "price", p.getPrice(),
                        "imageUrl", p.getImageUrl(), "stock", p.getStock()));
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new ApiException(400, message);
        }
    }
}
