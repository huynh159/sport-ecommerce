package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.Order;
import com.smart.sport.entity.OrderItem;
import com.smart.sport.entity.OrderStatus;
import com.smart.sport.entity.Review;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.OrderItemRepository;
import com.smart.sport.repository.OrderRepository;
import com.smart.sport.repository.ReviewRepository;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

    private final ReviewRepository reviews;

    private final OrderItemRepository orderItems;
    private final OrderRepository orders;

    public ReviewService(ReviewRepository reviews, OrderItemRepository orderItems, OrderRepository orders) {
        this.reviews = reviews;
        this.orderItems = orderItems;
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> byProduct(Integer productId) {
        return reviews.findByProductIdOrderByCreatedAtDesc(productId).stream().map(Views::reviewWithUser).toList();
    }

    public Map<String, Object> stats(Integer productId) {
        List<Integer> ratings = reviews.findRatings(productId);
        Map<Integer, Integer> distribution = new TreeMap<>(Map.of(1, 0, 2, 0, 3, 0, 4, 0, 5, 0));
        ratings.forEach(rating -> distribution.merge(rating, 1, Integer::sum));
        double average = ratings.stream().mapToInt(Integer::intValue).average().orElse(0);
        return Views.map("averageRating", average, "totalReviews", ratings.size(), "distribution", distribution);
    }

    public List<Map<String, Object>> mine(Integer userId) {
        return reviews.findByUserIdOrderById(userId).stream().map(Views::review).toList();
    }

    @Transactional
    public Map<String, Object> create(Integer userId, Body body) {
        Integer orderItemId = body.integer("orderItemId");
        if (orderItemId == null || body.integer("rating") == null) {
            throw new ApiException(400, "Sản phẩm đã mua và số sao là bắt buộc");
        }
        OrderItem item = orderItems.findById(orderItemId)
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm trong đơn hàng"));
        // Khoa don de bam gui hai lan khong tao hai danh gia
        Order order = orders.lock(item.getOrderId()).filter(o -> o.getUserId().equals(userId))
                .orElseThrow(() -> new ApiException(404, "Không tìm thấy sản phẩm trong đơn hàng"));
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new ApiException(400, "Chỉ được đánh giá sản phẩm trong đơn đã giao");
        }
        if (reviews.existsByOrderItemId(orderItemId)) {
            throw new ApiException(409, "Bạn đã đánh giá sản phẩm này");
        }
        Review review = new Review();
        review.setUserId(userId);
        review.setProductId(item.getProductId());
        fill(review, body);
        review.setVariation(body.string("variation"));
        review.setOrderItemId(orderItemId);
        return Views.review(reviews.save(review));
    }

    @Transactional
    public Map<String, Object> update(Integer id, Integer userId, Body body) {
        Review review = reviews.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(403, "Không có quyền sửa đánh giá này"));
        fill(review, body);
        return Views.review(review);
    }

    /** Bam lan dau la thich, bam lai la bo thich. */
    @Transactional
    public Map<String, Object> toggleLike(Integer id, Integer userId) {
        if (!reviews.existsById(id)) {
            throw new ApiException(404, "Không tìm thấy đánh giá");
        }
        boolean liked = reviews.addLike(id, userId) == 1;
        if (liked || reviews.removeLike(id, userId) == 1) {
            reviews.changeLikes(id, liked ? 1 : -1);
        }
        return Views.map("likes", reviews.findById(id).orElseThrow().getLikes(), "liked", liked);
    }

    private static void fill(Review review, Body body) {
        Integer rating = body.integer("rating");
        if (rating != null) {
            if (rating < 1 || rating > 5) {
                throw new ApiException(400, "Số sao phải từ 1 đến 5");
            }
            review.setRating(rating);
        }
        if (body.has("comment")) review.setComment(body.string("comment"));
        if (body.has("images")) review.setImages(body.string("images"));
    }
}
