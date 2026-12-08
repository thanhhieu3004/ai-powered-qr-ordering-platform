package com.booking.booking.service;

import com.booking.booking.domain.RestaurantTable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TableQrServiceTest {

    private final TableQrService service = new TableQrService("http://localhost:3000");

    @Test
    void generatesPngDataUrl() {
        String dataUrl = service.toDataUrl("http://localhost:3000/t/abc", 120);
        assertThat(dataUrl).startsWith("data:image/png;base64,");
        byte[] png = java.util.Base64.getDecoder().decode(dataUrl.substring("data:image/png;base64,".length()));
        assertThat(png).isNotEmpty();
        // PNG signature
        assertThat(png[0] & 0xFF).isEqualTo(0x89);
        assertThat(png[1]).isEqualTo((byte) 'P');
    }

    @Test
    void ensureQrBackfillsCodeAndImage() {
        RestaurantTable table = new RestaurantTable(1L, "B01", 4);
        table.setQrCode(null);
        table.setQrCodeImageUrl(null);

        assertThat(service.ensureQr(table)).isTrue();
        assertThat(table.getQrCode()).isNotNull();
        assertThat(table.getQrCodeImageUrl()).startsWith("data:image/png;base64,");
        assertThat(service.orderUrl(table.getQrCode())).contains("/t/");
    }
}