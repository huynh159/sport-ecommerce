package com.smart.sport.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Phi giao hang tu Giao Hang Tiet Kiem, loi hoac thieu token thi dung bang gia co dinh. */
@Component
public class ShippingFeeClient {

    private static final Logger log = LoggerFactory.getLogger(ShippingFeeClient.class);

    private final RestClient http = HttpClients.create("https://services.giaohangtietkiem.vn");
    private final String token;
    private final String pickProvince;
    private final String pickDistrict;
    private final String pickWard;

    public ShippingFeeClient(@Value("${GHTK_TOKEN:}") String token,
                             @Value("${GHTK_PICK_PROVINCE:}") String pickProvince,
                             @Value("${GHTK_PICK_DISTRICT:}") String pickDistrict,
                             @Value("${GHTK_PICK_WARD:}") String pickWard) {
        this.token = token;
        this.pickProvince = orDefault(pickProvince, "Đà Nẵng");
        this.pickDistrict = orDefault(pickDistrict, "Hải Châu");
        this.pickWard = orDefault(pickWard, "Phường Thạch Thang");
    }

    public Double calculate(String province, String district, String ward, String weight) {
        if (!token.isEmpty() && province != null && district != null) {
            try {
                JsonNode response = http.get()
                        .uri("/services/shipment/fee?pick_province={a}&pick_district={b}&pick_ward={c}&province={d}"
                                        + "&district={e}&ward={f}&weight={g}&deliver_option=none",
                                pickProvince, pickDistrict, pickWard, province, district, ward == null ? "" : ward, weight)
                        .header("Token", token)
                        .retrieve()
                        .body(JsonNode.class);
                if (response != null && response.path("success").asBoolean(false)) {
                    return response.path("fee").path("fee").asDouble();
                }
                log.warn("GHTK tu choi tinh phi, dung bang gia co dinh");
            } catch (RuntimeException e) {
                log.warn("GHTK loi, dung bang gia co dinh: {}", e.getMessage());
            }
        }
        return fixedFee(province);
    }

    static Double fixedFee(String province) {
        if (province != null && province.contains("Đà Nẵng")) {
            return 20_000.0;
        }
        if (province != null && (province.contains("Hà Nội") || province.contains("Hồ Chí Minh"))) {
            return 30_000.0;
        }
        return 40_000.0;
    }

    private static String orDefault(String value, String fallback) {
        return value.isEmpty() ? fallback : value;
    }
}
