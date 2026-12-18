package com.smart.sport.repository;

import com.smart.sport.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Integer> {
    List<Category> findAllByOrderByIdDesc();
}
