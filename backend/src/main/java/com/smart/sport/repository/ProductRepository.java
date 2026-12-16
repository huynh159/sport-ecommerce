package com.smart.sport.repository;

import com.smart.sport.entity.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    List<Product> findByStatusAndPinnedTrueOrderByIdDesc(String status);

    List<Product> findByStatusOrderById(String status);

    List<Product> findByCategoryIdAndStatusOrderByIdDesc(Integer categoryId, String status);

    List<Product> findByCategoryIdAndStatusAndIdNotOrderByIdDesc(Integer categoryId, String status, Integer id,
                                                                 Limit limit);

    List<Product> findByStatusAndStockLessThanOrderByStockAsc(String status, int stock, Limit limit);

    long countByStatus(String status);

    long countByCategoryId(Integer categoryId);

    /** Khoa theo thu tu id de hai don hang dong thoi khong deadlock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :ids order by p.id")
    List<Product> lockAll(Collection<Integer> ids);

    @Modifying
    @Query("delete from Product p where p.id = :id")
    int hardDelete(Integer id);

    @Modifying
    @Query("update Product p set p.status = 'HIDDEN' where p.id = :id")
    void hide(Integer id);
}
