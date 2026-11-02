package com.compadres.catalog.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import com.compadres.catalog.dto.CatalogItemRequest;
import com.compadres.catalog.dto.CategoryResponse;
import com.compadres.catalog.dto.ChapeResponse;
import com.compadres.catalog.dto.ColorResponse;
import com.compadres.catalog.dto.MaterialResponse;
import com.compadres.catalog.dto.TagResponse;
import com.compadres.catalog.repository.CatalogRepository;
import com.compadres.shared.exception.DataValidationException;
import com.compadres.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogService {

    private final CatalogRepository catalogRepository;

    // =========================================================================
    // 1. CATEGORIES
    // =========================================================================
    @Cacheable("categories")
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {
        return catalogRepository.findAllCategories();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "categories", allEntries = true)
    @Transactional
    public CategoryResponse createCategory(CatalogItemRequest request) {
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("La categoría", () -> catalogRepository.createCategory(name, slug));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "categories", allEntries = true)
    @Transactional
    public CategoryResponse updateCategory(String categoryId, CatalogItemRequest request) {
        UUID id = parseUuid(categoryId, "ID de categoría inválido");
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("La categoría", () -> catalogRepository.updateCategory(id, name, slug)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada: " + categoryId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "categories", allEntries = true)
    @Transactional
    public void deleteCategory(String categoryId) {
        UUID id = parseUuid(categoryId, "ID de categoría inválido");
        executeCatalogDelete("La categoría", categoryId, () -> catalogRepository.deleteCategory(id));
    }

    // =========================================================================
    // 2. MATERIALS
    // =========================================================================
    @Cacheable("materials")
    @Transactional(readOnly = true)
    public List<MaterialResponse> getAllMaterials() {
        return catalogRepository.findAllMaterials();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "materials", allEntries = true)
    @Transactional
    public MaterialResponse createMaterial(CatalogItemRequest request) {
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El material", () -> catalogRepository.createMaterial(name, slug));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "materials", allEntries = true)
    @Transactional
    public MaterialResponse updateMaterial(String materialId, CatalogItemRequest request) {
        UUID id = parseUuid(materialId, "ID de material inválido");
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El material", () -> catalogRepository.updateMaterial(id, name, slug)
                .orElseThrow(() -> new ResourceNotFoundException("Material no encontrado: " + materialId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "materials", allEntries = true)
    @Transactional
    public void deleteMaterial(String materialId) {
        UUID id = parseUuid(materialId, "ID de material inválido");
        executeCatalogDelete("El material", materialId, () -> catalogRepository.deleteMaterial(id));
    }

    // =========================================================================
    // 3. CHAPES (HERRAJES)
    // =========================================================================
    @Cacheable("chapes")
    @Transactional(readOnly = true)
    public List<ChapeResponse> getAllChapes() {
        return catalogRepository.findAllChapes();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "chapes", allEntries = true)
    @Transactional
    public ChapeResponse createChape(CatalogItemRequest request) {
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El herraje", () -> catalogRepository.createChape(name, slug));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "chapes", allEntries = true)
    @Transactional
    public ChapeResponse updateChape(String chapeId, CatalogItemRequest request) {
        UUID id = parseUuid(chapeId, "ID de herraje inválido");
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El herraje", () -> catalogRepository.updateChape(id, name, slug)
                .orElseThrow(() -> new ResourceNotFoundException("Herraje no encontrado: " + chapeId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "chapes", allEntries = true)
    @Transactional
    public void deleteChape(String chapeId) {
        UUID id = parseUuid(chapeId, "ID de herraje inválido");
        executeCatalogDelete("El herraje", chapeId, () -> catalogRepository.deleteChape(id));
    }

    // =========================================================================
    // 4. COLORS
    // =========================================================================
    @Cacheable("colors")
    @Transactional(readOnly = true)
    public List<ColorResponse> getAllColors() {
        return catalogRepository.findAllColors();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "colors", allEntries = true)
    @Transactional
    public ColorResponse createColor(CatalogItemRequest request) {
        String name = request.name().trim();
        return executeCatalogMutation("El color", () -> catalogRepository.createColor(name));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "colors", allEntries = true)
    @Transactional
    public ColorResponse updateColor(String colorId, CatalogItemRequest request) {
        UUID id = parseUuid(colorId, "ID de color inválido");
        String name = request.name().trim();
        return executeCatalogMutation("El color", () -> catalogRepository.updateColor(id, name)
                .orElseThrow(() -> new ResourceNotFoundException("Color no encontrado: " + colorId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "colors", allEntries = true)
    @Transactional
    public void deleteColor(String colorId) {
        UUID id = parseUuid(colorId, "ID de color inválido");
        executeCatalogDelete("El color", colorId, () -> catalogRepository.deleteColor(id));
    }

    // =========================================================================
    // 5. TAGS
    // =========================================================================
    @Cacheable("tags")
    @Transactional(readOnly = true)
    public List<TagResponse> getAllTags() {
        return catalogRepository.findAllTags();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "tags", allEntries = true)
    @Transactional
    public TagResponse createTag(CatalogItemRequest request) {
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El tag", () -> catalogRepository.createTag(name, slug));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "tags", allEntries = true)
    @Transactional
    public TagResponse updateTag(String tagId, CatalogItemRequest request) {
        UUID id = parseUuid(tagId, "ID de tag inválido");
        String name = request.name().trim();
        String slug = resolveSlug(request.name(), request.slug());
        return executeCatalogMutation("El tag", () -> catalogRepository.updateTag(id, name, slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tag no encontrado: " + tagId)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(value = "tags", allEntries = true)
    @Transactional
    public void deleteTag(String tagId) {
        UUID id = parseUuid(tagId, "ID de tag inválido");
        executeCatalogDelete("El tag", tagId, () -> catalogRepository.deleteTag(id));
    }

    // =========================================================================
    // HELPERS
    // =========================================================================
    private String resolveSlug(String name, String explicitSlug) {
        String source = (explicitSlug != null && !explicitSlug.isBlank()) ? explicitSlug : name;
        String normalized = Normalizer.normalize(source.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        if (normalized.isEmpty()) {
            throw new DataValidationException("No se pudo generar un slug válido a partir del nombre proporcionado.");
        }
        return normalized.length() > 50 ? normalized.substring(0, 50) : normalized;
    }

    private UUID parseUuid(String rawId, String errorMessage) {
        try {
            return UUID.fromString(rawId);
        } catch (IllegalArgumentException ex) {
            throw new DataValidationException(errorMessage + ": " + rawId);
        }
    }

    private <T> T executeCatalogMutation(String entityLabel, Supplier<T> action) {
        try {
            return action.get();
        } catch (DuplicateKeyException ex) {
            throw new DataValidationException(entityLabel + " ya existe con ese nombre o slug.");
        }
    }

    private void executeCatalogDelete(String entityLabel, String rawId, Supplier<Integer> deleteAction) {
        try {
            int deleted = deleteAction.get();
            if (deleted == 0) {
                throw new ResourceNotFoundException(entityLabel + " no existe: " + rawId);
            }
        } catch (DataIntegrityViolationException ex) {
            throw new DataValidationException(
                    entityLabel + " no se puede eliminar porque está asociado a uno o más proyectos.");
        }
    }
}
