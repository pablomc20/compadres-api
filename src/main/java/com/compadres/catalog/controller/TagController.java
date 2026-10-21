package com.compadres.catalog.controller;

import java.util.List;

import com.compadres.catalog.dto.CatalogItemRequest;
import com.compadres.catalog.dto.TagResponse;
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
@RequestMapping("/tags")
@RequiredArgsConstructor
public class TagController {

    private final CatalogService catalogService;

    @GetMapping("/all")
    public ResponseEntity<List<TagResponse>> getAllTags() {
        return ResponseEntity.ok(catalogService.getAllTags());
    }

    @PostMapping
    public ResponseEntity<TagResponse> createTag(@Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(catalogService.createTag(request));
    }

    @PutMapping("/{tagId}")
    public ResponseEntity<TagResponse> updateTag(
            @PathVariable String tagId,
            @Valid @RequestBody CatalogItemRequest request) {
        return ResponseEntity.ok(catalogService.updateTag(tagId, request));
    }

    @DeleteMapping("/{tagId}")
    public ResponseEntity<Void> deleteTag(@PathVariable String tagId) {
        catalogService.deleteTag(tagId);
        return ResponseEntity.noContent().build();
    }
}
