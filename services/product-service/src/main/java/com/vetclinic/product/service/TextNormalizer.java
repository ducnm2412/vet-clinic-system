package com.vetclinic.product.service;

import java.text.Normalizer;
import java.util.Locale;

// Chuẩn hoá chữ để tìm kiếm không phân biệt dấu và hoa thường
final class TextNormalizer {

    private TextNormalizer() {
    }

    // Bỏ dấu, hạ chữ thường và gộp khoảng trắng
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text.trim(), Normalizer.Form.NFD);
        return decomposed
                .replaceAll("\\p{M}+", "")
                // Chữ đ phải đổi tay vì không tách dấu được
                .replace('đ', 'd').replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    // Escape ký tự đại diện của LIKE
    static String escapeLike(String normalized) {
        return normalized.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
