package com.smart.sport.service;

import com.smart.sport.entity.Product;
import java.util.Objects;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Doc va sua cot variations (mang JSON cac phan loai color/size) cua mot san pham. */
final class Variations {

    private static final JsonMapper JSON = JsonMapper.shared();

    private final Product product;
    private final ArrayNode nodes;

    private Variations(Product product, ArrayNode nodes) {
        this.product = product;
        this.nodes = nodes;
    }

    /** JSON hong duoc coi nhu san pham khong co phan loai. */
    static Variations of(Product product) {
        return new Variations(product, parse(product.getVariations()));
    }

    static boolean isValid(String text) {
        return text == null || text.isBlank() || parse(text) != null;
    }

    private static ArrayNode parse(String text) {
        try {
            return text != null && !text.isBlank() && JSON.readTree(text) instanceof ArrayNode array ? array : null;
        } catch (JacksonException e) {
            return null;
        }
    }

    /** Co phan loai ma khach chua chon dung mot phan loai. */
    boolean isMissing(String color, String size) {
        return nodes != null && !nodes.isEmpty() && find(color, size) == null;
    }

    /** Phan loai co gia rieng thi dung gia do, khong ap salePrice cua san pham (giong trang chi tiet). */
    double price(String color, String size) {
        ObjectNode variation = find(color, size);
        double own = variation == null ? 0 : number(variation.get("price"));
        return own > 0 && own != product.getPrice() ? own : product.currentPrice();
    }

    int available(String color, String size) {
        ObjectNode variation = find(color, size);
        return variation != null && variation.hasNonNull("stock")
                ? Math.min(product.getStock(), (int) number(variation.get("stock"))) : product.getStock();
    }

    /** Cong (hoac tru neu am) ton kho cua san pham va cua phan loai. */
    void changeStock(String color, String size, int change) {
        product.setStock(product.getStock() + change);
        ObjectNode variation = find(color, size);
        if (variation != null && variation.hasNonNull("stock")) {
            variation.put("stock", (int) number(variation.get("stock")) + change);
            product.setVariations(JSON.writeValueAsString(nodes));
        }
    }

    private ObjectNode find(String color, String size) {
        if (nodes != null) {
            for (JsonNode node : nodes) {
                if (node instanceof ObjectNode variation && same(variation.get("color"), color)
                        && same(variation.get("size"), size)) {
                    return variation;
                }
            }
        }
        return null;
    }

    private static boolean same(JsonNode value, String expected) {
        String text = value == null || value.isNull() ? "" : value.asString();
        return Objects.equals(text, expected == null ? "" : expected);
    }

    private static double number(JsonNode value) {
        try {
            return value == null || value.isNull() ? 0 : Double.parseDouble(value.asString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
