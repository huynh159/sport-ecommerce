package com.smart.sport.repository;

import com.smart.sport.entity.FlashSaleItem;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FlashSaleItemRepository extends JpaRepository<FlashSaleItem, Integer> {

    @Query("""
            select i from FlashSaleItem i join fetch i.flashSale f
            where i.productId in :productIds and f.active = true and f.startAt <= :now and f.endAt > :now""")
    List<FlashSaleItem> findRunning(Collection<Integer> productIds, Instant now);

    /** San pham da nam trong mot flash sale khac co thoi gian giao nhau. */
    @Query("""
            select i from FlashSaleItem i join fetch i.flashSale f join fetch i.product
            where i.productId in :productIds and f.active = true and f.id <> :exceptSaleId
              and f.startAt < :endAt and f.endAt > :startAt""")
    List<FlashSaleItem> findOverlapping(Collection<Integer> productIds, Integer exceptSaleId, Instant startAt,
                                        Instant endAt);

    /** Tra ve 0 neu khong con du suat. */
    @Modifying
    @Query("update FlashSaleItem i set i.sold = i.sold + :quantity where i.id = :id and i.sold + :quantity <= i.quantity")
    int take(Integer id, int quantity);

    @Modifying
    @Query("update FlashSaleItem i set i.sold = greatest(0, i.sold - :quantity) where i.id = :id")
    void giveBack(Integer id, int quantity);

    /** So suat khach da mua, khong tinh don da huy. */
    @Query(nativeQuery = true, value = """
            select coalesce(sum(oi.quantity), 0) from order_items oi join orders o on o.id = oi.order_id
            where oi.flash_sale_item_id = :itemId and o.user_id = :userId and o.status <> 'CANCELLED'""")
    long countBoughtBy(Integer itemId, Integer userId);
}
