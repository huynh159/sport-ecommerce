package com.smart.sport.repository;

import com.smart.sport.entity.CartItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Integer> {
    List<CartItem> findByUserIdOrderById(Integer userId);

    List<CartItem> findByUserIdAndIdInOrderById(Integer userId, Collection<Integer> ids);

    List<CartItem> findByUserIdAndProductIdOrderById(Integer userId, Integer productId);

    Optional<CartItem> findByIdAndUserId(Integer id, Integer userId);

    void deleteByUserId(Integer userId);

    void deleteByUserIdAndIdIn(Integer userId, Collection<Integer> ids);
}
