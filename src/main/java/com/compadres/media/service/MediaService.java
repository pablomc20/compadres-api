package com.compadres.media.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.compadres.media.dto.ImageRenderResponse;
import com.compadres.media.dto.ImageResponse;
import com.compadres.media.dto.ImageUploadResponse;
import com.compadres.media.repository.MediaRepository;
import com.compadres.media.util.MediaFileUtils;
import com.compadres.shared.exception.AuthenticationException;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ForbiddenException;
import com.compadres.shared.exception.InternalServerException;
import com.compadres.shared.exception.ResourceNotFoundException;
import com.compadres.shared.security.UserAccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    private final MediaRepository mediaRepository;
    private final MediaStorageService mediaStorageService;
    private final UserAccessGuard userAccessGuard;

    @PreAuthorize("hasRole('EMPLOYEE')")
    public ImageUploadResponse uploadImages(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new DataValidationException("Debe proporcionar al menos un archivo para subir");
        }

        List<UUID> idImages = new ArrayList<>();

        for (MultipartFile file : files) {
            if (file.isEmpty()) {
                throw new DataValidationException("El archivo proporcionado está vacío");
            }

            String contentType = file.getContentType();
            if (!MediaFileUtils.isValidImageType(contentType)) {
                throw new DataValidationException(
                        "Tipo de archivo no válido (" + contentType + "). Solo se permiten imágenes JPEG, PNG, GIF o WEBP"
                );
            }

            byte[] fileBytes;
            try {
                fileBytes = file.getBytes();
            } catch (IOException e) {
                throw new DataValidationException("Error al leer el archivo: " + e.getMessage());
            }

            String ext = MediaFileUtils.getFileExtension(file.getOriginalFilename());
            String identifier = MediaFileUtils.generateIdentifier();
            String filename = MediaFileUtils.generateFilename(identifier);
            String format = MediaFileUtils.getFormatFromContentType(contentType);

            BufferedImage original = mediaStorageService.readImage(fileBytes);
            byte[] medBytes = mediaStorageService.formatImageMed(original, format);
            byte[] thumbBytes = mediaStorageService.formatImageThumb(original, format);

            String origKey = MediaFileUtils.buildOrigObjectName(identifier, filename, ext);
            String medKey = MediaFileUtils.buildMedObjectName(identifier, filename, ext);
            String thumbKey = MediaFileUtils.buildThumbObjectName(identifier, filename, ext);

            // Subir variantes a MinIO (fuera de transacción de base de datos)
            mediaStorageService.uploadBytes(fileBytes, origKey, contentType);
            mediaStorageService.uploadBytes(medBytes, medKey, contentType);
            mediaStorageService.uploadBytes(thumbBytes, thumbKey, contentType);

            // Insertar registro en base de datos
            UUID savedId;
            try {
                savedId = mediaRepository.save(filename, ext, file.getSize(), contentType);
            } catch (Exception e) {
                log.error("Fallo al guardar registro de imagen en BD, limpiando MinIO: {}", e.getMessage(), e);
                mediaStorageService.deleteFile(origKey);
                mediaStorageService.deleteFile(medKey);
                mediaStorageService.deleteFile(thumbKey);
                throw new InternalServerException(
                        "DATABASE_ERROR",
                        "Error al registrar la imagen en la base de datos"
                );
            }

            idImages.add(savedId);
        }

        return new ImageUploadResponse(idImages);
    }

    public ImageResponse getImageById(UUID id) {
        return mediaRepository.findById(id)
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la imagen con ID: " + id));
    }

    public List<ImageResponse> getAllImages() {
        return mediaRepository.findAll().stream()
                .map(this::mapToResponse)
                .toList();
    }

    @PreAuthorize("hasRole('EMPLOYEE')")
    public void deleteImage(UUID id) {
        MediaRepository.ImageEntity entity = mediaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la imagen con ID: " + id));

        String baseObjectName = MediaFileUtils.resolveMinioObjectName(entity.filename());
        mediaStorageService.deleteFile(baseObjectName + "_orig" + entity.ext());
        mediaStorageService.deleteFile(baseObjectName + "_med" + entity.ext());
        mediaStorageService.deleteFile(baseObjectName + "_thumb" + entity.ext());

        mediaRepository.deleteById(id);
    }

    public ImageRenderResponse getImageFile(String filenameWithVariant) {
        String baseFilename = MediaFileUtils.extractBaseFilename(filenameWithVariant);
        if (baseFilename == null) {
            throw new ResourceNotFoundException("Recurso no encontrado: " + filenameWithVariant);
        }

        UUID callerUserId = userAccessGuard.currentUserId();
        MediaRepository.ImageAccessRule accessRule = mediaRepository
                .findAccessRuleByFilename(baseFilename, callerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Recurso no encontrado: " + filenameWithVariant));

        boolean isPublicPortfolio = accessRule.publicPortfolio();
        boolean isUnauthenticatedAllowed = isPublicPortfolio || accessRule.clientShareable();
        if (!isUnauthenticatedAllowed) {
            if (callerUserId == null) {
                throw AuthenticationException.unauthorized();
            }
            if (!userAccessGuard.isEmployee() && !accessRule.accessibleByClient()) {
                throw new ForbiddenException("No cuenta con los permisos necesarios para acceder a esta imagen.");
            }
        }

        String objectKey = MediaFileUtils.resolveMinioObjectName(filenameWithVariant);
        ImageRenderResponse downloaded = mediaStorageService.downloadFile(objectKey);
        return new ImageRenderResponse(downloaded.data(), downloaded.mediaType(), isPublicPortfolio);
    }

    public boolean existsById(UUID id) {
        return mediaRepository.existsById(id);
    }

    private ImageResponse mapToResponse(MediaRepository.ImageEntity entity) {
        String formattedDate = entity.createdAt() != null ? DATE_FORMATTER.format(entity.createdAt()) : null;
        return new ImageResponse(
                entity.id(),
                entity.filename(),
                entity.ext(),
                entity.size(),
                entity.mimeType(),
                "/images/file/" + entity.filename() + "_orig" + entity.ext(),
                "/images/file/" + entity.filename() + "_med" + entity.ext(),
                "/images/file/" + entity.filename() + "_thumb" + entity.ext(),
                formattedDate
        );
    }
}
