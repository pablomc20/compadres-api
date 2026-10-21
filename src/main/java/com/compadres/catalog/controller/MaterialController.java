package com.compadres.catalog.controller;

import java.util.List;

import com.compadres.catalog.dto.CatalogItemRequest;
import com.compadres.catalog.dto.MaterialResponse;
import com.compadres.catalog.service.CatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/materials")
@RequiredArgsConstructor
public class MaterialController {

    private final CatalogService catalogService;

    @GetMapping("/all")
    public ResponseEntity<List<MaterialResponse>> getAllMaterials() {
        return ResponseEntity.ok(catalogService.getAllMaterials());
    }

    @PostMapping
    public ResponseEntity<MaterialResponse> createMaterial(@Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createMaterial(request));
    }

    @PutMapping("/{materialId}")
    public ResponseEntity<MaterialResponse> updateMaterial(
            @PathVariable String materialId,
            @Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.ok(catalogService.updateMaterial(materialId, request));
    }

    @DeleteMapping("/{materialId}")
    public ResponseEntity<Void> deleteMaterial(@PathVariable String materialId) {
        catalogService.deleteMaterial(materialId);
        return ResponseEntity.noContent().build();
    }
}
