package com.smart.sport.service;

import com.smart.sport.entity.Product;
import java.text.Normalizer;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class SearchText {

    private SearchText() {
    }

    /** "Giày Đá Bóng" thanh "giay da bong". */
    static String removeAccents(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase()
                .trim();
    }

    static String of(Product p, String categoryName) {
        return removeAccents(Stream.of(p.getName(), p.getDescription(), p.getBrand(), categoryName, p.getVariations())
                .map(value -> Objects.toString(value, ""))
                .collect(Collectors.joining(" ")));
    }
}
