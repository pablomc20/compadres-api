package com.compadres.catalog.controller;

import java.util.List;

import com.compadres.catalog.dto.CatalogItemRequest;
import com.compadres.catalog.dto.ChapeResponse;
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
@RequestMapping("/chapes")
@RequiredArgsConstructor
public class ChapeController {

    private final CatalogService catalogService;

    @GetMapping("/all")
    public ResponseEntity<List<ChapeResponse>> getAllChapes() {
        return ResponseEntity.ok(catalogService.getAllChapes());
    }

    @PostMapping
    public ResponseEntity<ChapeResponse> createChape(@Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createChape(request));
    }

    @PutMapping("/{chapeId}")
    public ResponseEntity<ChapeResponse> updateChape(
            @PathVariable String chapeId,
            @Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.ok(catalogService.updateChape(chapeId, request));
    }

    @DeleteMapping("/{chapeId}")
    public ResponseEntity<Void> deleteChape(@PathVariable String chapeId) {
        catalogService.deleteChape(chapeId);
        return ResponseEntity.noContent().build();
    }
}
