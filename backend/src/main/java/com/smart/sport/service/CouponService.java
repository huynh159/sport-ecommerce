package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.Coupon;
import com.smart.sport.entity.CouponType;
import com.smart.sport.entity.CouponUsage;
import com.smart.sport.entity.Order;
import com.smart.sport.exception.ApiException;
import com.smart.sport.repository.CouponRepository;
import com.smart.sport.repository.CouponUsageRepository;
import com.smart.sport.util.Dates;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CouponService {

    private final CouponRepository coupons;
    private final CouponUsageRepository usages;

    public CouponService(CouponRepository coupons, CouponUsageRepository usages) {
        this.coupons = coupons;
        this.usages = usages;
    }

    /** Ket qua ap mot ma vao don. error khac null thi ma khong dung duoc. */
    public record Applied(String code, Coupon coupon, double amount, String error) {
        boolean isShipping() {
            return coupon != null && coupon.getType() == CouponType.FREE_SHIPPING;
        }
    }

    public List<Map<String, Object>> list() {
        return coupons.findAllByOrderByIdDesc().stream().map(Views::coupon).toList();
    }

    public List<Map<String, Object>> listPublic() {
        return usable().stream().map(Views::coupon).toList();
    }

    /** Danh sach ma de khach chon luc thanh toan, ma dung duoc va giam nhieu nhat dung truoc. */
    public List<Map<String, Object>> available(Integer userId, double subtotal, Double shippingFee) {
        return usable().stream().map(coupon -> {
            String reason = reasonNotUsable(coupon, userId, subtotal, shippingFee);
            Map<String, Object> view = Views.coupon(coupon);
            view.put("usable", reason == null);
            view.put("reason", reason);
            view.put("discount", reason == null ? amount(coupon, subtotal, shippingFee) : 0.0);
            return view;
        }).sorted(Comparator.comparing((Map<String, Object> v) -> (Boolean) v.get("usable"))
                .thenComparing(v -> (Double) v.get("discount")).reversed()).toList();
    }

    private List<Coupon> usable() {
        Instant now = Instant.now();
        return coupons.findByActiveTrueAndExpiryDateGreaterThanEqualAndQuantityGreaterThanOrderByIdDesc(
                LocalDate.now(Dates.VIETNAM), 0).stream().filter(c -> c.isStarted(now)).toList();
    }

    /** Chi kiem tra ma con dung duoc, chua xet gia tri don hang. */
    public Map<String, Object> check(String code, Integer userId) {
        Coupon coupon = coupons.findFirstByCodeIgnoreCaseOrderById(code.trim())
                .orElseThrow(() -> new ApiException(404, "Mã giảm giá không tồn tại"));
        String reason = reasonNotUsable(coupon, userId, Double.MAX_VALUE, null);
        if (reason != null) {
            throw new ApiException(400, reason);
        }
        return Views.coupon(coupon);
    }

    /** Moi don dung toi da mot ma giam tien hang va mot ma mien phi van chuyen. */
    public List<Applied> apply(Integer userId, double subtotal, Double shippingFee, String... codes) {
        List<Applied> result = new ArrayList<>();
        Set<Boolean> usedSlots = new HashSet<>();
        for (String code : Arrays.stream(codes).filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase()).distinct().toList()) {
            Coupon coupon = coupons.findFirstByCodeIgnoreCaseOrderById(code).orElse(null);
            String error = coupon == null ? "Mã giảm giá không tồn tại"
                    : reasonNotUsable(coupon, userId, subtotal, shippingFee);
            if (error == null && !usedSlots.add(coupon.getType() == CouponType.FREE_SHIPPING)) {
                error = "Mỗi đơn chỉ dùng được một mã giảm giá và một mã miễn phí vận chuyển";
            }
            result.add(new Applied(code, coupon, error == null ? amount(coupon, subtotal, shippingFee) : 0, error));
        }
        return result;
    }

    private String reasonNotUsable(Coupon coupon, Integer userId, double subtotal, Double shippingFee) {
        Instant now = Instant.now();
        if (!coupon.isActive()) {
            return "Mã giảm giá đã bị vô hiệu hóa";
        }
        if (!coupon.isStarted(now)) {
            return "Mã giảm giá chưa đến thời gian sử dụng";
        }
        if (coupon.isExpired(now)) {
            return "Mã giảm giá đã hết hạn";
        }
        if (coupon.getQuantity() <= 0) {
            return "Mã giảm giá đã hết lượt sử dụng";
        }
        if (subtotal < coupon.getMinOrderAmount()) {
            return String.format(Locale.of("vi"), "Mã %s áp dụng cho đơn từ %,.0f đ", coupon.getCode(),
                    coupon.getMinOrderAmount());
        }
        if (reachedUserLimit(coupon, userId)) {
            return "Bạn đã dùng hết lượt của mã này";
        }
        if (coupon.getType() == CouponType.FREE_SHIPPING && shippingFee != null && shippingFee == 0) {
            return "Đơn hàng không mất phí vận chuyển";
        }
        return null;
    }

    private boolean reachedUserLimit(Coupon coupon, Integer userId) {
        return coupon.getPerUserLimit() != null && userId != null
                && usages.countByCouponIdAndUserId(coupon.getId(), userId) >= coupon.getPerUserLimit();
    }

    private static double amount(Coupon coupon, double subtotal, Double shippingFee) {
        return coupon.discountFor(subtotal, shippingFee == null ? 0 : shippingFee);
    }

    /** takeOne() khoa dong ma giam gia nen hai don dong thoi cua mot khach khong cung vuot qua gioi han. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void redeem(Coupon coupon, Order order) {
        if (coupons.takeOne(coupon.getId()) == 0) {
            throw new ApiException(409, "Mã giảm giá đã hết lượt sử dụng");
        }
        if (reachedUserLimit(coupon, order.getUserId())) {
            throw new ApiException(409, "Bạn đã dùng hết lượt của mã này");
        }
        CouponUsage usage = new CouponUsage();
        usage.setCouponId(coupon.getId());
        usage.setUserId(order.getUserId());
        usage.setOrderId(order.getId());
        usages.save(usage);
    }

    /** Tra lai luot ma khi huy don. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(Order order) {
        if (order.getCouponId() != null) {
            coupons.giveBackOne(order.getCouponId());
        }
        if (order.getShippingCouponId() != null) {
            coupons.giveBackOne(order.getShippingCouponId());
        }
        usages.deleteByOrderId(order.getId());
    }

    @Transactional
    public Map<String, Object> create(Body body) {
        Coupon coupon = new Coupon();
        coupon.setPerUserLimit(1);
        fill(coupon, body);
        return Views.coupon(coupons.save(coupon));
    }

    @Transactional
    public Map<String, Object> update(Integer id, Body body) {
        Coupon coupon = find(id);
        fill(coupon, body);
        return Views.coupon(coupon);
    }

    @Transactional
    public Map<String, Object> toggle(Integer id) {
        Coupon coupon = find(id);
        coupon.setActive(!coupon.isActive());
        return Views.coupon(coupon);
    }

    @Transactional
    public void delete(Integer id) {
        coupons.delete(find(id));
    }

    private Coupon find(Integer id) {
        return coupons.findById(id).orElseThrow(() -> new ApiException(404, "Không tìm thấy coupon"));
    }

    private void fill(Coupon coupon, Body body) {
        if (body.has("code")) {
            coupon.setCode(body.text("code") == null ? null : body.text("code").trim().toUpperCase());
        }
        if (body.has("name")) coupon.setName(body.text("name"));
        if (body.text("type") != null) {
            coupon.setType(Arrays.stream(CouponType.values()).filter(t -> t.name().equals(body.text("type")))
                    .findFirst().orElseThrow(() -> new ApiException(400, "Loại mã giảm giá không hợp lệ")));
        }
        if (body.has("discountPercent")) coupon.setDiscountPercent(orZero(body.integer("discountPercent")));
        if (body.has("discountAmount")) coupon.setDiscountAmount(body.decimal("discountAmount"));
        if (body.has("maxDiscount")) coupon.setMaxDiscount(body.decimal("maxDiscount"));
        if (body.has("minOrderAmount")) {
            coupon.setMinOrderAmount(Optional.ofNullable(body.decimal("minOrderAmount")).orElse(0.0));
        }
        if (body.has("startAt")) {
            coupon.setStartAt(body.text("startAt") == null ? null : Dates.parse(body.text("startAt")));
        }
        if (body.text("expiryDate") != null) {
            coupon.setExpiryDate(LocalDate.ofInstant(Dates.parse(body.text("expiryDate")), ZoneOffset.UTC));
        }
        if (body.has("isActive")) coupon.setActive(Boolean.TRUE.equals(body.raw("isActive")));
        if (body.has("quantity")) coupon.setQuantity(orZero(body.integer("quantity")));
        if (body.has("perUserLimit")) coupon.setPerUserLimit(body.integer("perUserLimit"));
        validate(coupon);
    }

    private void validate(Coupon c) {
        require(c.getCode() != null && c.getExpiryDate() != null, "Mã và ngày hết hạn là bắt buộc");
        switch (c.getType()) {
            case PERCENT -> require(c.getDiscountPercent() >= 1 && c.getDiscountPercent() <= 100,
                    "Phần trăm giảm phải từ 1 đến 100");
            case FIXED -> require(c.getDiscountAmount() != null && c.getDiscountAmount() > 0,
                    "Số tiền giảm phải lớn hơn 0");
            case FREE_SHIPPING -> { }
        }
        require(c.getMaxDiscount() == null || c.getMaxDiscount() > 0, "Mức giảm tối đa phải lớn hơn 0");
        require(c.getMinOrderAmount() >= 0, "Giá trị đơn tối thiểu không hợp lệ");
        require(c.getQuantity() >= 0, "Số lượng không hợp lệ");
        require(c.getPerUserLimit() == null || c.getPerUserLimit() > 0, "Giới hạn mỗi khách phải lớn hơn 0");
        require(c.getStartAt() == null || c.getStartAt().isBefore(c.expiresAt()),
                "Thời gian bắt đầu phải trước ngày hết hạn");
        require(coupons.findFirstByCodeIgnoreCaseOrderById(c.getCode())
                .filter(other -> !other.getId().equals(c.getId())).isEmpty(), "Mã giảm giá đã tồn tại!");
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new ApiException(400, message);
        }
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }
}
