package com.compadres.media.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.compadres.media.dto.ImageRenderResponse;
import com.compadres.media.dto.ImageResponse;
import com.compadres.media.dto.ImageUploadResponse;
import com.compadres.media.service.MediaService;
import com.compadres.shared.exception.DataValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    @GetMapping("/images/{id}")
    public ResponseEntity<ImageResponse> getImageById(@PathVariable UUID id) {
        return ResponseEntity.ok(mediaService.getImageById(id));
    }

    @GetMapping("/images")
    public ResponseEntity<List<ImageResponse>> getAllImages() {
        return ResponseEntity.ok(mediaService.getAllImages());
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageUploadResponse> uploadImages(
            @RequestParam(value = "file", required = false) List<MultipartFile> filesParam,
            @RequestParam(value = "files", required = false) List<MultipartFile> pluralFilesParam) {

        List<MultipartFile> targets = new ArrayList<>();
        if (filesParam != null) {
            targets.addAll(filesParam);
        }
        if (pluralFilesParam != null) {
            targets.addAll(pluralFilesParam);
        }

        if (targets.isEmpty()) {
            throw new DataValidationException("Debe enviar al menos un archivo en el campo 'file'");
        }

        ImageUploadResponse response = mediaService.uploadImages(targets);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/images/{id}")
    public ResponseEntity<Void> deleteImage(@PathVariable UUID id) {
        mediaService.deleteImage(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping({"/images/file/{filename}", "/file/{filename}"})
    public ResponseEntity<byte[]> getImageFile(@PathVariable String filename) {
        ImageRenderResponse render = mediaService.getImageFile(filename);
        String cacheControl = render.publicCacheable()
                ? "public, max-age=86400"
                : "private, no-store";

        return ResponseEntity.ok()
                .contentType(Objects.requireNonNull(render.mediaType()))
                .header(HttpHeaders.CACHE_CONTROL, cacheControl)
                .body(render.data());
    }
}
