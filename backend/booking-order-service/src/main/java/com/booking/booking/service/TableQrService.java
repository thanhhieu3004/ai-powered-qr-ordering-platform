package com.booking.booking.service;

import com.booking.booking.domain.RestaurantTable;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sinh QR code cho bàn: deep link công khai {@code {baseUrl}/t/{qrCode}} + ảnh PNG (data URL).
 *
 * <p>Dùng {@code com.google.zxing:core} + {@code ImageIO} của JDK, không cần thêm thư viện ảnh.</p>
 */
@Service
public class TableQrService {

    private static final Logger log = LoggerFactory.getLogger(TableQrService.class);
    private static final int DEFAULT_SIZE = 240;

    private final String publicBaseUrl;

    public TableQrService(@Value("${app.public-base-url:http://localhost:3000}") String publicBaseUrl) {
        // Bỏ dấu '/' cuối cho nhất quán
        this.publicBaseUrl = publicBaseUrl.endsWith("/")
                ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1)
                : publicBaseUrl;
    }

    /** URL công khai mà khách mở sau khi quét QR. */
    public String orderUrl(UUID qrCode) {
        return publicBaseUrl + "/t/" + qrCode;
    }

    /**
     * Đảm bảo bàn có qrCode + ảnh QR. Chỉ thực sự sinh ảnh khi còn thiếu.
     *
     * @return {@code true} nếu entity có thay đổi cần lưu.
     */
    public boolean ensureQr(RestaurantTable table) {
        boolean changed = false;
        if (table.getQrCode() == null) {
            table.setQrCode(UUID.randomUUID());
            changed = true;
        }
        if (table.getQrCodeImageUrl() == null || table.getQrCodeImageUrl().isBlank()) {
            table.setQrCodeImageUrl(toDataUrl(orderUrl(table.getQrCode()), DEFAULT_SIZE));
            changed = true;
        }
        return changed;
    }

    /** Ảnh QR PNG (data URL) từ nội dung bất kỳ. */
    public String toDataUrl(String content, int size) {
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(toPng(content, size));
    }

    /** Ảnh QR PNG dạng bytes để tải/in. */
    public byte[] toPng(String content, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            BufferedImage image = toImage(matrix);
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                ImageIO.write(image, "PNG", out);
                return out.toByteArray();
            }
        } catch (WriterException | IOException ex) {
            log.error("Không sinh được QR code cho nội dung '{}': {}", content, ex.getMessage());
            throw new IllegalStateException("Không sinh được QR code", ex);
        }
    }

    private BufferedImage toImage(BitMatrix matrix) {
        int width = matrix.getWidth();
        int height = matrix.getHeight();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int black = 0xFF000000;
        int white = 0xFFFFFFFF;
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, matrix.get(x, y) ? black : white);
            }
        }
        return image;
    }
}
