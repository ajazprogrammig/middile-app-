package com.cmart.billing.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

public class QrCodeGenerator {

    public static final int DEFAULT_SIZE = 300;

    private QrCodeGenerator() {
    }

    /**
     * Builds the JSON payload that the Android scanner app parses into
     * Product Name, MRP, Sale Price, and Product/QR ID.
     */
    public static String buildJsonPayload(
            String qr_code,
            String productName,
            String batchId,
            String mrp,
            String salePrice
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"product_id\":\"").append(escapeJson(safeTrim(qr_code))).append("\",");
        sb.append("\"product_name\":\"").append(escapeJson(safeTrim(productName))).append("\",");
        sb.append("\"mrp\":").append(formatJsonNumberOrString(mrp)).append(",");
        sb.append("\"sale_price\":").append(formatJsonNumberOrString(salePrice));
        sb.append("}");
        return sb.toString();
    }

    /**
     * Generates a standard scannable QR code PNG image as byte[] using ZXing.
     */
    public static byte[] generateQrPngBytes(String payload, int size) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("QR payload cannot be empty");
        }
        int dimension = size > 0 ? Math.max(DEFAULT_SIZE, size) : DEFAULT_SIZE;

        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 4);

            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix bitMatrix = qrCodeWriter.encode(payload, BarcodeFormat.QR_CODE, dimension, dimension, hints);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);
            return outputStream.toByteArray();
        } catch (Exception ex) {
            throw new RuntimeException("Failed to generate standard QR PNG image", ex);
        }
    }

    /**
     * Convenience helper: builds JSON payload and returns PNG byte[] at size 300.
     */
    public static byte[] generateProductQrPng(
            String qr_code,
            String productName,
            String batchId,
            String mrp,
            String salePrice
    ) {
        return generateProductQrPng(qr_code, productName, batchId, mrp, salePrice, DEFAULT_SIZE);
    }

    /**
     * Convenience helper: builds JSON payload and returns PNG byte[] directly.
     */
    public static byte[] generateProductQrPng(
            String qr_code,
            String productName,
            String batchId,
            String mrp,
            String salePrice,
            int size
    ) {
        int dimension = size > 0 ? Math.max(DEFAULT_SIZE, size) : DEFAULT_SIZE;
        String jsonPayload = buildJsonPayload(qr_code, productName, batchId, mrp, salePrice);
        return generateQrPngBytes(jsonPayload, dimension);
    }

    private static String formatJsonNumberOrString(String value) {
        String trimmed = safeTrim(value);
        if (trimmed.isEmpty()) {
            return "0";
        }
        try {
            double num = Double.parseDouble(trimmed);
            if (Double.isNaN(num) || Double.isInfinite(num)) {
                return "\"" + escapeJson(trimmed) + "\"";
            }
            if (num % 1.0 == 0.0) {
                return Long.toString((long) num);
            }
            return Double.toString(num);
        } catch (NumberFormatException ex) {
            return "\"" + escapeJson(trimmed) + "\"";
        }
    }

    private static String escapeJson(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}