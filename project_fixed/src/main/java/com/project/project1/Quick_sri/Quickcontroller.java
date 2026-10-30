package com.project.project1.Quick_sri;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;

@RestController
public class Quickcontroller {

    @Autowired
    private Quickservice ser;

    // ─────────────────────────────────────────────
    //  PRODUCT
    // ─────────────────────────────────────────────

    @Operation(summary = "Add a new product (images are uploaded separately)")
    @PostMapping("/add")
    public String add_data(@RequestBody Quickcollection data, Principal principal) {
        return ser.save_product_data(data);
    }

    @Operation(summary = "List products. Filters: category, q (name/brand/SKU search), activeOnly. "
            + "sort = newest | oldest | priceAsc | priceDesc | name")
    @GetMapping("/quick/products")
    public List<Quickcollection> listProducts(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(defaultValue = "newest") String sort) {
        return ser.listProducts(category, q, activeOnly, sort);
    }

    @Operation(summary = "Products whose stock is at or below their low-stock threshold (active products only)")
    @GetMapping("/quick/products/low-stock")
    public List<Quickcollection> lowStock() {
        return ser.lowStockProducts();
    }

    @Operation(summary = "Category dropdown values")
    @GetMapping("/quick/categories")
    public List<String> categories() {
        return Quickcollection.ALLOWED_CATEGORIES;
    }

    @Operation(summary = "Get one product by productId (= SKU code)")
    @GetMapping("/quick/product/{productId}")
    public ResponseEntity<?> getProduct(@PathVariable String productId) {
        Optional<Quickcollection> product = ser.getProduct(productId);
        if (product.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("status", "error", "message", "Product not found"));
        }
        return ResponseEntity.ok(product.get());
    }

    @Operation(summary = "Update product details (send the full form again; SKU and images do not change)")
    @PutMapping("/quick/product/{productId}")
    public ResponseEntity<Map<String, Object>> updateProduct(
            @PathVariable String productId,
            @RequestBody Quickcollection data) {
        return respond(ser.updateProduct(productId, data));
    }

    @Operation(summary = "Show or hide product in catalog")
    @PatchMapping("/quick/product/{productId}/active")
    public ResponseEntity<Map<String, Object>> setActive(
            @PathVariable String productId,
            @RequestParam("value") boolean value) {
        return respond(ser.setActive(productId, value));
    }

    @Operation(summary = "Set stock quantity")
    @PatchMapping("/quick/product/{productId}/stock")
    public ResponseEntity<Map<String, Object>> setStock(
            @PathVariable String productId,
            @RequestParam("stock") int stock) {
        return respond(ser.setStock(productId, stock));
    }

    @Operation(summary = "Delete product and all its images")
    @DeleteMapping("/quick/product/{productId}")
    public ResponseEntity<Map<String, Object>> deleteProduct(@PathVariable String productId) {
        return respond(ser.deleteProduct(productId));
    }

    // ─────────────────────────────────────────────
    //  IMAGES
    // ─────────────────────────────────────────────

    @Operation(summary = "Upload product images (max 4 per product, 2 MB each)")
    @PostMapping(value = "/quick/product/{productId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadImages(
            @PathVariable String productId,
            @RequestPart("images") List<MultipartFile> images) throws IOException {
        return respond(ser.addImages(productId, images));
    }

    @Operation(summary = "View a product image")
    @GetMapping("/quick/image/{id}")
    public ResponseEntity<Resource> getImage(@PathVariable String id) throws IOException {

        GridFsResource file = ser.getImage(id);
        if (file == null) {
            return ResponseEntity.notFound().build();
        }

        MediaType type;
        try {
            type = MediaType.parseMediaType(file.getContentType());
        } catch (Exception e) {
            type = MediaType.IMAGE_JPEG; // content type na mile to default
        }

        // Image ka id kabhi nahi badalta, isliye cache kar sakte hain
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic())
                .body(new InputStreamResource(file.getInputStream()));
    }

    @Operation(summary = "Delete one product image")
    @DeleteMapping("/quick/product/{productId}/images/{imageId}")
    public ResponseEntity<Map<String, Object>> deleteImage(
            @PathVariable String productId,
            @PathVariable String imageId) {
        return respond(ser.deleteImage(productId, imageId));
    }

    // ─────────────────────────────────────────────
    //  Helper: service ke "error" result ko sahi HTTP status me badalta hai (400 ya 404)
    // ─────────────────────────────────────────────
    private ResponseEntity<Map<String, Object>> respond(Map<String, Object> result) {
        if ("error".equals(result.get("status"))) {
            int code = result.get("code") instanceof Integer c ? c : 400;
            return ResponseEntity.status(code).body(result);
        }
        return ResponseEntity.ok(result);
    }
}