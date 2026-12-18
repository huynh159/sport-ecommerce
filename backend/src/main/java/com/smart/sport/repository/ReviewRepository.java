package com.smart.sport.repository;

import com.smart.sport.entity.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, Integer> {
    List<Review> findByProductIdOrderByCreatedAtDesc(Integer productId);

    List<Review> findByUserIdOrderById(Integer userId);

    Optional<Review> findByIdAndUserId(Integer id, Integer userId);

    @Query("select r.rating from Review r where r.productId = :productId")
    List<Integer> findRatings(Integer productId);

    boolean existsByOrderItemId(Integer orderItemId);

    @Modifying(clearAutomatically = true)
    @Query("update Review r set r.likes = r.likes + :change where r.id = :id")
    int changeLikes(Integer id, int change);

    /** Tra ve 0 neu user da thich tu truoc. */
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into review_likes (review_id, user_id) values (:reviewId, :userId) on conflict do nothing""")
    int addLike(Integer reviewId, Integer userId);

    @Modifying
    @Query(nativeQuery = true, value = "delete from review_likes where review_id = :reviewId and user_id = :userId")
    int removeLike(Integer reviewId, Integer userId);
}
