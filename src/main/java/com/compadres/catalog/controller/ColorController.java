package com.compadres.catalog.controller;

import java.util.List;

import com.compadres.catalog.dto.CatalogItemRequest;
import com.compadres.catalog.dto.ColorResponse;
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
@RequestMapping("/colors")
@RequiredArgsConstructor
public class ColorController {

    private final CatalogService catalogService;

    @GetMapping("/all")
    public ResponseEntity<List<ColorResponse>> getAllColors() {
        return ResponseEntity.ok(catalogService.getAllColors());
    }

    @PostMapping
    public ResponseEntity<ColorResponse> createColor(@Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createColor(request));
    }

    @PutMapping("/{colorId}")
    public ResponseEntity<ColorResponse> updateColor(
            @PathVariable String colorId,
            @Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.ok(catalogService.updateColor(colorId, request));
    }

    @DeleteMapping("/{colorId}")
    public ResponseEntity<Void> deleteColor(@PathVariable String colorId) {
        catalogService.deleteColor(colorId);
        return ResponseEntity.noContent().build();
    }
}
