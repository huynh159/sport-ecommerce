package com.smart.sport.service;

import com.smart.sport.entity.FlashSaleItem;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.Product;
import com.smart.sport.repository.FlashSaleItemRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Noi duy nhat quyet dinh gia ban, dung chung cho gio hang, xem truoc don va dat don. */
@Service
public class PricingService {

    private final FlashSaleItemRepository flashItems;

    public PricingService(FlashSaleItemRepository flashItems) {
        this.flashItems = flashItems;
    }

    /** regularPrice la gia khi khong co flash sale; note giai thich vi sao dong nay khong duoc gia flash sale. */
    public record PricedLine(OrderItem item, Product product, double regularPrice, String note) {
        public double amount() {
            return item.getPrice() * item.getQuantity();
        }
    }

    public Map<Integer, FlashSaleItem> runningFlashItems(Collection<Integer> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return flashItems.findRunning(productIds, Instant.now()).stream()
                .collect(Collectors.toMap(FlashSaleItem::getProductId, Function.identity(), (a, b) -> a));
    }

    /** Tinh gia cho cac dong cua cung mot don. Ca dong duoc gia flash sale hoac khong, khong tach doi. */
    public List<PricedLine> price(Integer userId, List<OrderItem> items, Map<Integer, Product> products) {
        Map<Integer, FlashSaleItem> flash = runningFlashItems(products.keySet());
        Map<Integer, Long> usedInThisOrder = new HashMap<>();
        List<PricedLine> lines = new ArrayList<>();
        for (OrderItem item : items) {
            Product product = products.get(item.getProductId());
            double regular = Variations.of(product).price(item.getColor(), item.getSize());
            item.setPrice(regular);
            item.setFlashSaleItemId(null);
            String note = null;
            FlashSaleItem sale = flash.get(item.getProductId());
            if (sale != null && sale.getSalePrice() < regular) {
                long wanted = usedInThisOrder.getOrDefault(sale.getId(), 0L) + item.getQuantity();
                note = refuse(sale, userId, wanted);
                if (note == null) {
                    item.setPrice(sale.getSalePrice());
                    item.setFlashSaleItemId(sale.getId());
                    usedInThisOrder.put(sale.getId(), wanted);
                }
            }
            lines.add(new PricedLine(item, product, regular, note));
        }
        return lines;
    }

    private String refuse(FlashSaleItem sale, Integer userId, long wanted) {
        if (sale.remaining() == 0) {
            return "Đã hết suất Flash Sale, tính theo giá thường";
        }
        if (wanted > sale.remaining()) {
            return "Flash Sale chỉ còn %d suất, giảm số lượng để được giá này".formatted(sale.remaining());
        }
        Integer limit = sale.getPerUserLimit();
        if (limit != null && flashItems.countBoughtBy(sale.getId(), userId) + wanted > limit) {
            return "Mỗi khách chỉ được mua %d sản phẩm giá Flash Sale".formatted(limit);
        }
        return null;
    }
}
