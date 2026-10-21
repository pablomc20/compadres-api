package com.compadres.media.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

import com.compadres.media.dto.ImageRenderResponse;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.InternalServerException;
import com.compadres.shared.exception.ResourceNotFoundException;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class MediaStorageService {

    private final MinioClient minioClient;
    private final String bucketName;

    public MediaStorageService(
            MinioClient minioClient,
            @Value("${minio.bucket.name}") String bucketName) {
        this.minioClient = minioClient;
        this.bucketName = bucketName;
    }

    public void uploadFile(InputStream stream, long size, String objectKey, String contentType) {
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .stream(stream, size, -1)
                            .contentType(contentType)
                            .build()
            );
        } catch (Exception e) {
            log.error("Error al subir archivo a MinIO con clave '{}': {}", objectKey, e.getMessage(), e);
            throw new InternalServerException(
                    "STORAGE_UPLOAD_ERROR",
                    "Error al subir el archivo al almacenamiento: " + e.getMessage()
            );
        }
    }

    public void uploadBytes(byte[] bytes, String objectKey, String contentType) {
        uploadFile(new ByteArrayInputStream(bytes), bytes.length, objectKey, contentType);
    }

    public ImageRenderResponse downloadFile(String objectKey) {
        try (var response = minioClient.getObject(
                GetObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectKey)
                        .build())) {

            byte[] data = response.readAllBytes();
            String contentType = response.headers().get("content-type");
            MediaType mediaType;
            try {
                mediaType = (contentType != null && !contentType.isBlank())
                        ? MediaType.parseMediaType(contentType)
                        : MediaType.APPLICATION_OCTET_STREAM;
            } catch (Exception ex) {
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }

            return new ImageRenderResponse(data, mediaType);
        } catch (ErrorResponseException e) {
            if ("NoSuchKey".equalsIgnoreCase(e.errorResponse().code())) {
                throw new ResourceNotFoundException("Archivo no encontrado en almacenamiento: " + objectKey);
            }
            log.error("Error MinIO al descargar archivo '{}': {}", objectKey, e.getMessage());
            throw new ResourceNotFoundException("Recurso no encontrado: " + objectKey);
        } catch (Exception e) {
            log.error("Error inesperado al descargar archivo '{}': {}", objectKey, e.getMessage());
            throw new ResourceNotFoundException("Recurso no encontrado o no disponible: " + objectKey);
        }
    }

    public void deleteFile(String objectKey) {
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectKey)
                            .build()
            );
        } catch (Exception e) {
            log.warn("No se pudo eliminar el archivo '{}' de MinIO: {}", objectKey, e.getMessage());
        }
    }

    public BufferedImage readImage(byte[] imageBytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (image == null) {
                throw new DataValidationException("El archivo proporcionado no es una imagen reconocible");
            }
            return image;
        } catch (IOException e) {
            throw new DataValidationException("Error al leer la imagen: " + e.getMessage());
        }
    }

    public byte[] formatImageMed(BufferedImage original, String format) {
        try (ByteArrayOutputStream medOutput = new ByteArrayOutputStream()) {
            Thumbnails.of(original)
                    .size(1280, 1280)
                    .outputQuality(0.8)
                    .outputFormat(format)
                    .toOutputStream(medOutput);
            return medOutput.toByteArray();
        } catch (IOException e) {
            log.error("Error al generar imagen mediana con Thumbnailator: {}", e.getMessage());
            throw new InternalServerException(
                    "IMAGE_PROCESSING_ERROR",
                    "Error al optimizar imagen (mediana): " + e.getMessage()
            );
        }
    }

    public byte[] formatImageThumb(BufferedImage original, String format) {
        try (ByteArrayOutputStream thumbOutput = new ByteArrayOutputStream()) {
            Thumbnails.of(original)
                    .size(300, 300)
                    .outputQuality(0.7)
                    .outputFormat(format)
                    .toOutputStream(thumbOutput);
            return thumbOutput.toByteArray();
        } catch (IOException e) {
            log.error("Error al generar miniatura con Thumbnailator: {}", e.getMessage());
            throw new InternalServerException(
                    "IMAGE_PROCESSING_ERROR",
                    "Error al optimizar imagen (miniatura): " + e.getMessage()
            );
        }
    }
}
