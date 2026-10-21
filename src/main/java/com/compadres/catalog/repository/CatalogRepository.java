package com.compadres.catalog.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.compadres.catalog.dto.CategoryResponse;
import com.compadres.catalog.dto.ChapeResponse;
import com.compadres.catalog.dto.ColorResponse;
import com.compadres.catalog.dto.MaterialResponse;
import com.compadres.catalog.dto.TagResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogRepository {

    private final JdbcClient jdbcClient;

    // =========================================================================
    // 1. CATEGORIES
    // =========================================================================
    public List<CategoryResponse> findAllCategories() {
        String sql = "SELECT category_id::text AS id_category, name, slug FROM categories ORDER BY name";
        return jdbcClient.sql(sql)
                .query(CategoryResponse.class)
                .list();
    }

    public CategoryResponse createCategory(String name, String slug) {
        String sql = """
                INSERT INTO categories (name, slug)
                VALUES (:name, :slug)
                RETURNING category_id::text AS id_category, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .query(CategoryResponse.class)
                .single();
    }

    public Optional<CategoryResponse> updateCategory(UUID categoryId, String name, String slug) {
        String sql = """
                UPDATE categories
                SET name = :name, slug = :slug
                WHERE category_id = :categoryId
                RETURNING category_id::text AS id_category, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .param("categoryId", categoryId)
                .query(CategoryResponse.class)
                .optional();
    }

    public int deleteCategory(UUID categoryId) {
        return jdbcClient.sql("DELETE FROM categories WHERE category_id = :categoryId")
                .param("categoryId", categoryId)
                .update();
    }

    // =========================================================================
    // 2. MATERIALS
    // =========================================================================
    public List<MaterialResponse> findAllMaterials() {
        String sql = "SELECT material_id::text AS id_material, name, slug FROM materials ORDER BY name";
        return jdbcClient.sql(sql)
                .query(MaterialResponse.class)
                .list();
    }

    public MaterialResponse createMaterial(String name, String slug) {
        String sql = """
                INSERT INTO materials (name, slug)
                VALUES (:name, :slug)
                RETURNING material_id::text AS id_material, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .query(MaterialResponse.class)
                .single();
    }

    public Optional<MaterialResponse> updateMaterial(UUID materialId, String name, String slug) {
        String sql = """
                UPDATE materials
                SET name = :name, slug = :slug
                WHERE material_id = :materialId
                RETURNING material_id::text AS id_material, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .param("materialId", materialId)
                .query(MaterialResponse.class)
                .optional();
    }

    public int deleteMaterial(UUID materialId) {
        return jdbcClient.sql("DELETE FROM materials WHERE material_id = :materialId")
                .param("materialId", materialId)
                .update();
    }

    // =========================================================================
    // 3. CHAPES (HERRAJES)
    // =========================================================================
    public List<ChapeResponse> findAllChapes() {
        String sql = "SELECT chape_id::text AS id_chape, name, slug FROM chapes ORDER BY name";
        return jdbcClient.sql(sql)
                .query(ChapeResponse.class)
                .list();
    }

    public ChapeResponse createChape(String name, String slug) {
        String sql = """
                INSERT INTO chapes (name, slug)
                VALUES (:name, :slug)
                RETURNING chape_id::text AS id_chape, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .query(ChapeResponse.class)
                .single();
    }

    public Optional<ChapeResponse> updateChape(UUID chapeId, String name, String slug) {
        String sql = """
                UPDATE chapes
                SET name = :name, slug = :slug
                WHERE chape_id = :chapeId
                RETURNING chape_id::text AS id_chape, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .param("chapeId", chapeId)
                .query(ChapeResponse.class)
                .optional();
    }

    public int deleteChape(UUID chapeId) {
        return jdbcClient.sql("DELETE FROM chapes WHERE chape_id = :chapeId")
                .param("chapeId", chapeId)
                .update();
    }

    // =========================================================================
    // 4. COLORS
    // =========================================================================
    public List<ColorResponse> findAllColors() {
        String sql = "SELECT color_id::text AS id_color, name FROM colors ORDER BY name";
        return jdbcClient.sql(sql)
                .query(ColorResponse.class)
                .list();
    }

    public ColorResponse createColor(String name) {
        String sql = """
                INSERT INTO colors (name)
                VALUES (:name)
                RETURNING color_id::text AS id_color, name
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .query(ColorResponse.class)
                .single();
    }

    public Optional<ColorResponse> updateColor(UUID colorId, String name) {
        String sql = """
                UPDATE colors
                SET name = :name
                WHERE color_id = :colorId
                RETURNING color_id::text AS id_color, name
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("colorId", colorId)
                .query(ColorResponse.class)
                .optional();
    }

    public int deleteColor(UUID colorId) {
        return jdbcClient.sql("DELETE FROM colors WHERE color_id = :colorId")
                .param("colorId", colorId)
                .update();
    }

    // =========================================================================
    // 5. TAGS
    // =========================================================================
    public List<TagResponse> findAllTags() {
        String sql = "SELECT tag_id::text AS id_tag, name, slug FROM tags ORDER BY name";
        return jdbcClient.sql(sql)
                .query(TagResponse.class)
                .list();
    }

    public TagResponse createTag(String name, String slug) {
        String sql = """
                INSERT INTO tags (name, slug)
                VALUES (:name, :slug)
                RETURNING tag_id::text AS id_tag, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .query(TagResponse.class)
                .single();
    }

    public Optional<TagResponse> updateTag(UUID tagId, String name, String slug) {
        String sql = """
                UPDATE tags
                SET name = :name, slug = :slug
                WHERE tag_id = :tagId
                RETURNING tag_id::text AS id_tag, name, slug
                """;
        return jdbcClient.sql(sql)
                .param("name", name)
                .param("slug", slug)
                .param("tagId", tagId)
                .query(TagResponse.class)
                .optional();
    }

    public int deleteTag(UUID tagId) {
        return jdbcClient.sql("DELETE FROM tags WHERE tag_id = :tagId")
                .param("tagId", tagId)
                .update();
    }
}
