package com.compadres.media.util;

import java.util.Set;
import java.util.UUID;

public final class MediaFileUtils {

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/gif",
            "image/webp"
    );

    private MediaFileUtils() {
    }

    public static boolean isValidImageType(String contentType) {
        return contentType != null && ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase());
    }

    public static String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf('.') == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.')).toLowerCase();
    }

    public static String getFormatFromContentType(String contentType) {
        if (contentType == null) {
            return "JPEG";
        }
        return switch (contentType.toLowerCase()) {
            case "image/png" -> "PNG";
            case "image/gif" -> "GIF";
            case "image/webp" -> "WEBP";
            default -> "JPEG";
        };
    }

    public static String generateIdentifier() {
        return String.valueOf(System.currentTimeMillis());
    }

    public static String generateFilename(String identifier) {
        return "image-" + identifier + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public static String buildOrigObjectName(String identifier, String filename, String extension) {
        return identifier + "/" + filename + "_orig" + extension;
    }

    public static String buildMedObjectName(String identifier, String filename, String extension) {
        return identifier + "/" + filename + "_med" + extension;
    }

    public static String buildThumbObjectName(String identifier, String filename, String extension) {
        return identifier + "/" + filename + "_thumb" + extension;
    }

    public static String resolveMinioObjectName(String filenameWithVariant) {
        if (filenameWithVariant == null || !filenameWithVariant.contains("-")) {
            return filenameWithVariant;
        }

        String[] parts = filenameWithVariant.split("-");
        if (parts.length >= 3) {
            return parts[1] + "/" + filenameWithVariant;
        }

        return filenameWithVariant;
    }

    /**
     * Extrae el nombre base ({@code images.filename}) a partir del nombre con variante y extensión
     * (p. ej. {@code image-1700000-abcd1234_med.jpg} -&gt; {@code image-1700000-abcd1234}).
     * Devuelve {@code null} si el nombre contiene secuencias de salto de ruta o no incluye una variante válida.
     */
    public static String extractBaseFilename(String filenameWithVariant) {
        if (filenameWithVariant == null || filenameWithVariant.isBlank()) {
            return null;
        }
        if (filenameWithVariant.contains("..")
                || filenameWithVariant.contains("/")
                || filenameWithVariant.contains("\\")) {
            return null;
        }
        int dotIndex = filenameWithVariant.lastIndexOf('.');
        String withoutExt = dotIndex > 0 ? filenameWithVariant.substring(0, dotIndex) : filenameWithVariant;
        for (String suffix : new String[]{"_orig", "_med", "_thumb"}) {
            if (withoutExt.endsWith(suffix) && withoutExt.length() > suffix.length()) {
                return withoutExt.substring(0, withoutExt.length() - suffix.length());
            }
        }
        return null;
    }
}
