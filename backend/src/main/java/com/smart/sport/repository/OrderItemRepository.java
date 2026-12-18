package com.smart.sport.repository;

import com.smart.sport.entity.OrderItem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderItemRepository extends JpaRepository<OrderItem, Integer> {

    interface SoldCount {
        Integer getProductId();

        long getSold();
    }

    /** So luong da giao thanh cong cua tung san pham. */
    @Query(nativeQuery = true, value = """
            select oi.product_id as "productId", sum(oi.quantity) as sold
            from order_items oi join orders o on o.id = oi.order_id
            where o.status = 'DELIVERED' and oi.product_id in (:productIds) group by oi.product_id""")
    List<SoldCount> countSold(Collection<Integer> productIds);
}
