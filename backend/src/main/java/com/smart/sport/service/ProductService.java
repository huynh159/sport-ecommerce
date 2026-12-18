package com.smart.sport.service;

import com.smart.sport.dto.Body;
import com.smart.sport.dto.Views;
import com.smart.sport.entity.Category;
import com.smart.sport.entity.FlashSaleItem;
import com.smart.sport.entity.Product;
import com.smart.sport.entity.ProductImage;
import com.smart.sport.exception.ApiException;
import com.smart.sport.integration.GeminiEmbeddingClient;
import com.smart.sport.repository.CategoryRepository;
import com.smart.sport.repository.OrderItemRepository.SoldCount;
import com.smart.sport.repository.OrderItemRepository;
import com.smart.sport.repository.ProductImageRepository;
import com.smart.sport.repository.ProductRepository;
import com.smart.sport.repository.ProductVectorRepository;
import com.smart.sport.repository.ReviewRepository;
import com.smart.sport.repository.ProductVectorRepository.Scored;
import com.smart.sport.repository.ProductVectorRepository.StoredVector;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ProductService {

    private static final String ACTIVE = "ACTIVE";
    private static final String NOT_FOUND = "Không tìm thấy sản phẩm";
    private static final double SEARCH_THRESHOLD = 0.65;
    private static final double RECOMMEND_THRESHOLD = 0.5;
    private static final int RECOMMEND_LIMIT = 8;

    private final ProductRepository products;
    private final ProductImageRepository images;
    private final CategoryRepository categories;
    private final ReviewRepository reviews;
    private final ProductVectorRepository vectors;
    private final EmbeddingService embeddings;
    private final GeminiEmbeddingClient gemini;
    private final TransactionTemplate tx;
    private final PricingService pricing;
    private final OrderItemRepository orderItems;

    public ProductService(ProductRepository products, ProductImageRepository images, CategoryRepository categories,
                          ReviewRepository reviews, ProductVectorRepository vectors, EmbeddingService embeddings,
                          GeminiEmbeddingClient gemini, TransactionTemplate tx, PricingService pricing,
                          OrderItemRepository orderItems) {
        this.products = products;
        this.images = images;
        this.categories = categories;
        this.reviews = reviews;
        this.vectors = vectors;
        this.embeddings = embeddings;
        this.gemini = gemini;
        this.tx = tx;
        this.pricing = pricing;
        this.orderItems = orderItems;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(int page, int size, String search, Integer categoryId, boolean includeHidden,
                                    String baseUrl) {
        List<Specification<Product>> filters = new ArrayList<>();
        if (!includeHidden) {
            filters.add((p, q, cb) -> cb.equal(p.get("status"), ACTIVE));
        }
        if (categoryId != null && categoryId != 0) {
            filters.add((p, q, cb) -> cb.equal(p.get("categoryId"), categoryId));
        }
        // Moi tu khoa deu phai xuat hien o it nhat mot truong
        Stream.of(search.split("\\s+")).filter(term -> !term.isEmpty())
                .forEach(term -> filters.add(matches(term, true)));

        Page<Product> result = products.findAll(Specification.allOf(filters),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        List<Map<String, Object>> content = result.map(p -> withCategory(p, baseUrl)).getContent();
        return Views.map(
                "content", includeHidden ? content : addSaleInfo(content),
                "totalElements", result.getTotalElements(),
                "totalPages", result.getTotalPages(),
                "number", page);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> pinned(String baseUrl) {
        return addSaleInfo(products.findByStatusAndPinnedTrueOrderByIdDesc(ACTIVE).stream()
                .map(p -> withCategory(p, baseUrl)).toList());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> byCategory(Integer categoryId, String baseUrl) {
        return addSaleInfo(products.findByCategoryIdAndStatusOrderByIdDesc(categoryId, ACTIVE).stream()
                .map(p -> withImages(p, baseUrl)).toList());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> get(Integer id, String baseUrl) {
        return addSaleInfo(List.of(withCategory(find(id), baseUrl))).getFirst();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(Integer id, String baseUrl) {
        Map<String, Object> view = get(id, baseUrl);
        view.put("reviews", reviews.findByProductIdOrderByCreatedAtDesc(id).stream()
                .map(Views::reviewWithUser).toList());
        return view;
    }

    /** San pham co vector gan nhat; khong du thi lay cung danh muc. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> recommend(Integer id, String baseUrl) {
        Product product = products.findById(id).orElse(null);
        if (product == null) {
            return List.of();
        }
        Optional<float[]> vector = vectors.find(id);
        if (vector.isPresent()) {
            List<Scored> similar = mostSimilar(vector.get(), vectors.findActive()).stream()
                    .filter(s -> !s.productId().equals(id) && s.similarity() > RECOMMEND_THRESHOLD)
                    .limit(RECOMMEND_LIMIT).toList();
            if (similar.size() >= 3) {
                return addSaleInfo(load(similar, (p, s) -> {
                    Map<String, Object> view = withImages(p, baseUrl);
                    view.put("similarity", s.similarity());
                    return view;
                }));
            }
        }
        return addSaleInfo(products.findByCategoryIdAndStatusAndIdNotOrderByIdDesc(product.getCategoryId(), ACTIVE,
                id, Limit.of(RECOMMEND_LIMIT)).stream().map(p -> withImages(p, baseUrl)).toList());
    }

    public Map<String, Object> searchByAi(String query, int limit, String baseUrl) {
        long start = System.currentTimeMillis();
        float[] queryVector; // goi Gemini truoc khi mo transaction de khong giu ket noi DB
        try {
            queryVector = gemini.embed(query);
        } catch (RuntimeException e) {
            throw new ApiException(500, "Tìm kiếm AI thất bại: " + e.getMessage());
        }
        return tx.execute(status -> {
            List<StoredVector> indexed = vectors.findActive();
            List<Scored> top = mostSimilar(queryVector, indexed).stream()
                    .filter(s -> s.similarity() >= SEARCH_THRESHOLD).limit(limit).toList();
            List<Map<String, Object>> content = new ArrayList<>(load(top, (p, s) -> {
                Map<String, Object> view = withCategory(p, baseUrl);
                view.put("similarity", Math.round(s.similarity() * 100) / 100.0);
                view.put("searchType", "ai");
                return view;
            }));
            long elapsed = System.currentTimeMillis() - start;

            if (top.size() < 3 && limit > top.size()) {
                List<Integer> found = top.stream().map(Scored::productId).toList();
                Specification<Product> active = (p, q, cb) -> cb.equal(p.get("status"), ACTIVE);
                Specification<Product> notFound = (p, q, cb) ->
                        found.isEmpty() ? cb.conjunction() : cb.not(p.get("id").in(found));
                products.findAll(Specification.allOf(active, notFound, matches(query, false)),
                        PageRequest.of(0, limit - top.size(), Sort.by("id"))).forEach(p -> {
                            Map<String, Object> view = withCategory(p, baseUrl);
                            view.put("similarity", null);
                            view.put("searchType", "text");
                            content.add(view);
                        });
            }
            return Views.map("content", addSaleInfo(content), "totalElements", content.size(), "totalPages", 1, "number", 0,
                    "searchMeta", Views.map("query", query, "method", top.isEmpty() ? "text_fallback" : "vector",
                            "indexedProducts", indexed.size(), "elapsed", elapsed + "ms"));
        });
    }

    public Map<String, Object> create(Body body) {
        Product saved = tx.execute(status -> {
            Product product = new Product();
            apply(body, product);
            products.save(product);
            saveImages(product.getId(), body);
            return product;
        });
        embeddings.embedInBackground(saved.getId());
        return Views.product(saved);
    }

    public Map<String, Object> update(Integer id, Body body) {
        Product saved = tx.execute(status -> {
            Product product = products.lockAll(List.of(id)).stream().findFirst()
                    .orElseThrow(() -> new ApiException(404, NOT_FOUND));
            checkStockNotChanged(body, product);
            apply(body, product);
            if (body.raw("imageUrls") instanceof List<?>) {
                images.deleteByProductId(id);
                saveImages(id, body);
            }
            return product;
        });
        embeddings.embedInBackground(id);
        return Views.product(saved);
    }

    @Transactional
    public Map<String, Object> togglePin(Integer id) {
        Product product = find(id);
        product.setPinned(!product.isPinned());
        return Views.product(product);
    }

    /** San pham da co trong don hang thi chi an di de giu lich su mua hang. */
    public String delete(Integer id) {
        try {
            Integer deleted = tx.execute(status -> products.hardDelete(id));
            if (deleted == null || deleted == 0) {
                throw new ApiException(404, NOT_FOUND);
            }
            return "Đã xóa sản phẩm";
        } catch (DataIntegrityViolationException e) {
            tx.executeWithoutResult(status -> products.hide(id));
            return "Sản phẩm đã phát sinh dữ liệu, đã chuyển sang trạng thái ẩn";
        }
    }

    private Product find(Integer id) {
        return products.findById(id).orElseThrow(() -> new ApiException(404, NOT_FOUND));
    }

    /**
     * Form sua san pham gui kem ton kho luc mo form (expectedStock, expectedVariations). Trong luc do co don hang moi
     * thi khong ghi de, neu khong so vua ban se bi cong lai vao kho.
     */
    private static void checkStockNotChanged(Body body, Product p) {
        boolean stockChanged = body.has("expectedStock")
                && !Objects.equals(body.integer("expectedStock"), p.getStock());
        boolean variationsChanged = body.has("expectedVariations") && !Objects.equals(
                Objects.requireNonNullElse(body.string("expectedVariations"), "[]"),
                Objects.requireNonNullElse(p.getVariations(), "[]"));
        if (stockChanged || variationsChanged) {
            throw new ApiException(409, "Tồn kho vừa thay đổi do có đơn hàng mới, vui lòng mở lại sản phẩm rồi sửa");
        }
    }

    /** Thong tin cho trang ban hang: so da ban va gia flash sale (ghi vao salePrice de moi noi deu hien dung). */
    private List<Map<String, Object>> addSaleInfo(List<Map<String, Object>> views) {
        if (views.isEmpty()) {
            return views;
        }
        List<Integer> ids = views.stream().map(v -> (Integer) v.get("id")).toList();
        Map<Integer, Long> sold = orderItems.countSold(ids).stream()
                .collect(Collectors.toMap(SoldCount::getProductId, SoldCount::getSold));
        Map<Integer, FlashSaleItem> flash = pricing.runningFlashItems(ids);
        for (Map<String, Object> view : views) {
            Integer id = (Integer) view.get("id");
            view.put("totalSold", sold.getOrDefault(id, 0L));
            FlashSaleItem item = flash.get(id);
            if (item != null) {
                view.put("flashSale", Views.map("name", item.getFlashSale().getName(),
                        "price", item.getSalePrice(), "endAt", item.getFlashSale().getEndAt(),
                        "quantity", item.getQuantity(), "sold", item.getSold(), "remaining", item.remaining(),
                        "perUserLimit", item.getPerUserLimit()));
                Double salePrice = (Double) view.get("salePrice");
                double current = salePrice != null && salePrice > 0 ? salePrice : (Double) view.get("price");
                if (item.remaining() > 0 && item.getSalePrice() < current) {
                    view.put("salePrice", item.getSalePrice());
                }
            }
        }
        return views;
    }

    private void apply(Body body, Product p) {
        if (body.has("name")) p.setName(body.string("name"));
        if (body.has("price")) p.setPrice(body.decimal("price"));
        if (body.has("description")) p.setDescription(body.string("description"));
        if (body.has("stock")) p.setStock(Optional.ofNullable(body.integer("stock")).orElse(0));
        if (body.has("imageUrl")) p.setImageUrl(body.string("imageUrl"));
        if (body.has("brand")) p.setBrand(body.string("brand"));
        if (body.has("salePrice")) p.setSalePrice(body.decimal("salePrice"));
        if (body.has("sku")) p.setSku(body.string("sku"));
        if (body.has("status")) p.setStatus(body.string("status"));
        if (body.has("variations")) p.setVariations(body.string("variations"));
        if (body.has("categoryId")) p.setCategoryId(body.integer("categoryId"));
        if (body.has("isPinned")) p.setPinned(Boolean.TRUE.equals(body.raw("isPinned")));
        if (p.getName() == null || p.getPrice() == null || p.getCategoryId() == null || p.getStatus() == null) {
            throw new ApiException(400, "Tên, giá, trạng thái và danh mục sản phẩm là bắt buộc");
        }
        if (p.getPrice() <= 0 || p.getStock() < 0) {
            throw new ApiException(400, "Giá phải lớn hơn 0 và tồn kho không được âm");
        }
        if (p.getSalePrice() != null && p.getSalePrice() == 0) {
            p.setSalePrice(null);
        }
        if (p.getSalePrice() != null && (p.getSalePrice() < 0 || p.getSalePrice() >= p.getPrice())) {
            throw new ApiException(400, "Giá khuyến mãi phải thấp hơn giá gốc");
        }
        if (!Variations.isValid(p.getVariations())) {
            throw new ApiException(400, "Dữ liệu phân loại không hợp lệ");
        }
        String categoryName = categories.findById(p.getCategoryId()).map(Category::getName)
                .orElseThrow(() -> new ApiException(400, "Danh mục không tồn tại"));
        p.setSearchText(SearchText.of(p, categoryName));
    }

    private void saveImages(Integer productId, Body body) {
        images.saveAll(body.list("imageUrls").stream()
                .filter(String.class::isInstance).map(String.class::cast)
                .filter(url -> !url.isBlank())
                .map(url -> {
                    ProductImage image = new ProductImage();
                    image.setProductId(productId);
                    image.setImageUrl(url);
                    return image;
                }).toList());
    }

    private static Specification<Product> matches(String term, boolean allFields) {
        return (p, q, builder) -> {
            HibernateCriteriaBuilder cb = (HibernateCriteriaBuilder) builder;
            Function<String, Expression<String>> field = p::get;
            List<Predicate> any = new ArrayList<>();
            for (String name : allFields ? List.of("name", "description", "brand", "sku")
                    : List.of("name", "description", "brand")) {
                any.add(cb.ilike(field.apply(name), contains(term), '\\'));
            }
            if (allFields) {
                any.add(cb.ilike(field.apply("searchText"), contains(SearchText.removeAccents(term)), '\\'));
            }
            return cb.or(any.toArray(Predicate[]::new));
        };
    }

    private static String contains(String term) {
        return "%" + term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private static List<Scored> mostSimilar(float[] target, List<StoredVector> candidates) {
        return candidates.stream()
                .map(v -> new Scored(v.productId(), ProductVectorRepository.cosineSimilarity(target, v.values())))
                .sorted(Comparator.comparingDouble(Scored::similarity).reversed())
                .toList();
    }

    private interface ScoredView {
        Map<String, Object> render(Product product, Scored score);
    }

    private List<Map<String, Object>> load(List<Scored> scores, ScoredView view) {
        Map<Integer, Product> byId = products.findAllById(scores.stream().map(Scored::productId).toList()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return scores.stream().filter(s -> byId.containsKey(s.productId()))
                .map(s -> view.render(byId.get(s.productId()), s)).toList();
    }

    private static Map<String, Object> withCategory(Product p, String baseUrl) {
        Map<String, Object> view = withImages(p, baseUrl);
        view.put("category", Views.category(p.getCategory()));
        return view;
    }

    private static Map<String, Object> withImages(Product p, String baseUrl) {
        Map<String, Object> view = Views.product(p);
        view.put("imageUrl", absolute(p.getImageUrl(), baseUrl));
        view.put("images", Views.images(p));
        view.put("imageUrls", p.getImages().stream().map(i -> absolute(i.getImageUrl(), baseUrl)).toList());
        return view;
    }

    private static String absolute(String url, String baseUrl) {
        if (url == null || url.isEmpty() || url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        return baseUrl + (url.startsWith("/") ? "" : "/") + url;
    }
}
