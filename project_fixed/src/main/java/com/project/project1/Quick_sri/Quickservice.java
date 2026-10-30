package com.project.project1.Quick_sri;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.gridfs.GridFsOperations;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.mongodb.client.gridfs.model.GridFSFile;

@Service
public class Quickservice {

    // Product ke andar jo URL save hoga uska prefix: /quick/image/<gridfsId>
    public static final String IMAGE_URL_PREFIX = "/quick/image/";

    private static final int MAX_IMAGES_PER_PRODUCT = 4;
    private static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024; // 2 MB

    @Autowired
    private QuicksriRepositoy repo;

    @Autowired
    private GridFsTemplate gridFsTemplate;

    @Autowired
    private GridFsOperations gridFsOperations;

    // ─────────────────────────────────────────────
    //  PRODUCT ADD   (POST /add)
    // ─────────────────────────────────────────────
    public String save_product_data(Quickcollection data) {

        String err = data.validateAndNormalize();
        if (err != null) {
            return err;
        }

        // SKU url me bhi aata hai, isliye sirf safe characters
        if (!data.getSkuCode().matches("[A-Z0-9._-]+")) {
            return "SKU code can contain only letters, numbers, dot, dash and underscore";
        }

        if (repo.existsByProductId(data.getProductId()) || repo.existsBySkuCode(data.getSkuCode())) {
            return "Product already exists";
        }

        // Images sirf upload API se judengi, /add se nahi
        data.setId(null);
        data.setImages(new ArrayList<>());
        data.setCreatedAt(LocalDateTime.now());
        data.setUpdatedAt(LocalDateTime.now());

        try {
            repo.save(data);
        } catch (DuplicateKeyException e) {
            return "Product already exists";
        }
        return "Product added successfully";
    }

    // ─────────────────────────────────────────────
    //  PRODUCT LIST / SEARCH   (GET /quick/products)
    //  sort: newest (default) | oldest | priceAsc | priceDesc | name
    // ─────────────────────────────────────────────
    public List<Quickcollection> listProducts(String category, String q, boolean activeOnly, String sortBy) {

        Sort sort = buildSort(sortBy);
        boolean hasCategory = category != null && !category.isBlank();
        boolean hasQuery = q != null && !q.isBlank();

        List<Quickcollection> list;

        if (hasQuery) {
            String regex = Pattern.quote(q.trim());
            list = activeOnly ? repo.searchActive(regex, sort) : repo.search(regex, sort);
            if (hasCategory) {
                String cat = category.trim();
                list = list.stream().filter(p -> cat.equalsIgnoreCase(p.getCategory())).toList();
            }
        } else if (hasCategory) {
            list = activeOnly
                    ? repo.findAllActiveByCategory(category.trim(), sort)
                    : repo.findByCategoryIgnoreCase(category.trim(), sort);
        } else {
            list = activeOnly ? repo.findAllActive(sort) : repo.findAll(sort);
        }
        return list;
    }

    private Sort buildSort(String sortBy) {
        if (sortBy == null) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        return switch (sortBy) {
            case "oldest" -> Sort.by(Sort.Direction.ASC, "createdAt");
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "price");
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price");
            case "name" -> Sort.by(Sort.Direction.ASC, "productName");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    // ─────────────────────────────────────────────
    //  PRODUCT GET / LOW STOCK
    // ─────────────────────────────────────────────
    public Optional<Quickcollection> getProduct(String productId) {
        return find(productId);
    }

    public List<Quickcollection> lowStockProducts() {
        return repo.findLowStock();
    }

    // ─────────────────────────────────────────────
    //  PRODUCT UPDATE   (PUT /quick/product/{productId})
    //  Poora form dobara bhejna hai. SKU aur images nahi badalte.
    // ─────────────────────────────────────────────
    public Map<String, Object> updateProduct(String productId, Quickcollection data) {

        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();

        // SKU badalna allowed nahi, purana hi rakho
        data.setSkuCode(product.getSkuCode() != null ? product.getSkuCode() : product.getProductId());

        String err = data.validateAndNormalize();
        if (err != null) {
            return error(err);
        }

        product.setProductName(data.getProductName());
        product.setBrand(data.getBrand());
        product.setCategory(data.getCategory());
        product.setUnit(data.getUnit());
        product.setDescription(data.getDescription());
        product.setMrp(data.getMrp());
        product.setPrice(data.getPrice());
        product.setStock(data.getStock());
        product.setLowStockThreshold(data.getLowStockThreshold());
        product.setActive(data.isActive());
        if (product.getSkuCode() == null) {
            product.setSkuCode(data.getSkuCode());
        }
        product.setUpdatedAt(LocalDateTime.now());
        repo.save(product);

        return success("Product updated", product);
    }

    // ─────────────────────────────────────────────
    //  ACTIVE ON / OFF   (PATCH .../active?value=true)
    // ─────────────────────────────────────────────
    public Map<String, Object> setActive(String productId, boolean active) {
        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();
        product.setActive(active);
        product.setUpdatedAt(LocalDateTime.now());
        repo.save(product);
        return success(active ? "Product is now active" : "Product is now hidden from catalog", product);
    }

    // ─────────────────────────────────────────────
    //  STOCK SET   (PATCH .../stock?stock=50)
    // ─────────────────────────────────────────────
    public Map<String, Object> setStock(String productId, int stock) {
        if (stock < 0) {
            return error("Stock cannot be negative");
        }
        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();
        product.setStock(stock);
        product.setUpdatedAt(LocalDateTime.now());
        repo.save(product);
        return success("Stock updated", product);
    }

    // ─────────────────────────────────────────────
    //  PRODUCT DELETE   (DELETE /quick/product/{productId})
    //  Product ke saath uski GridFS images bhi delete hoti hain
    // ─────────────────────────────────────────────
    public Map<String, Object> deleteProduct(String productId) {
        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();

        if (product.getImages() != null) {
            for (String url : product.getImages()) {
                if (url != null && url.startsWith(IMAGE_URL_PREFIX)) {
                    String imageId = url.substring(IMAGE_URL_PREFIX.length());
                    if (ObjectId.isValid(imageId)) {
                        gridFsTemplate.delete(query(where("_id").is(new ObjectId(imageId))));
                    }
                }
            }
        }
        repo.delete(product);

        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("message", "Product deleted");
        return res;
    }

    // ─────────────────────────────────────────────
    //  IMAGE UPLOAD  (max 4 per product, 2 MB each)
    // ─────────────────────────────────────────────
    public Map<String, Object> addImages(String productId, List<MultipartFile> files) throws IOException {

        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();

        if (product.getImages() == null) {
            product.setImages(new ArrayList<>());
        }

        // khali files hata do
        List<MultipartFile> valid = new ArrayList<>();
        if (files != null) {
            for (MultipartFile f : files) {
                if (f != null && !f.isEmpty()) {
                    valid.add(f);
                }
            }
        }
        if (valid.isEmpty()) {
            return error("Please select at least one image");
        }

        int current = product.getImages().size();
        if (current + valid.size() > MAX_IMAGES_PER_PRODUCT) {
            return error("Maximum " + MAX_IMAGES_PER_PRODUCT + " images allowed per product. "
                    + "Already uploaded: " + current + ", trying to add: " + valid.size());
        }

        // Pehle sab check karo, tabhi store karo (adhoori upload na ho)
        for (MultipartFile f : valid) {
            String ct = f.getContentType();
            if (ct == null || !ct.startsWith("image/")) {
                return error("Only image files are allowed: " + f.getOriginalFilename());
            }
            if (f.getSize() > MAX_IMAGE_BYTES) {
                return error("Image too large (max 2 MB): " + f.getOriginalFilename());
            }
        }
             for (MultipartFile f : valid) {
            String ct = f.getContentType();
            if (ct == null || !java.util.Set.of("image/jpeg", "image/png", "image/webp").contains(ct.toLowerCase())) {
                return error("Only JPG, PNG or WEBP images are allowed: " + f.getOriginalFilename());
            }
            if (f.getSize() > MAX_IMAGE_BYTES) {
                return error("Image too large (max 2 MB): " + f.getOriginalFilename());
            }
        }

        for (MultipartFile f : valid) {
            String name = f.getOriginalFilename() != null ? f.getOriginalFilename() : "product-image";
            try (InputStream in = f.getInputStream()) {
                ObjectId id = gridFsTemplate.store(in, name, f.getContentType());
                product.getImages().add(IMAGE_URL_PREFIX + id.toHexString());
            }
        }

        product.setUpdatedAt(LocalDateTime.now());
        repo.save(product);

        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("message", "Images uploaded successfully");
        res.put("count", product.getImages().size());
        res.put("images", product.getImages());
        return res;
    }

    // ─────────────────────────────────────────────
    //  IMAGE FETCH  (GET /quick/image/{id})
    // ─────────────────────────────────────────────
    public GridFsResource getImage(String id) {
        if (id == null || !ObjectId.isValid(id)) {
            return null;
        }
        GridFSFile file = gridFsTemplate.findOne(query(where("_id").is(new ObjectId(id))));
        if (file == null) {
            return null;
        }
        return gridFsOperations.getResource(file);
    }

    // ─────────────────────────────────────────────
    //  IMAGE DELETE
    // ─────────────────────────────────────────────
    public Map<String, Object> deleteImage(String productId, String imageId) {

        if (imageId == null || !ObjectId.isValid(imageId)) {
            return error("Valid imageId is required");
        }

        Optional<Quickcollection> found = find(productId);
        if (found.isEmpty()) {
            return notFound("Product not found");
        }
        Quickcollection product = found.get();

        String url = IMAGE_URL_PREFIX + imageId;
        if (product.getImages() == null || !product.getImages().remove(url)) {
            return error("This image does not belong to the product");
        }

        gridFsTemplate.delete(query(where("_id").is(new ObjectId(imageId))));

        product.setUpdatedAt(LocalDateTime.now());
        repo.save(product);

        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("message", "Image deleted");
        res.put("count", product.getImages().size());
        res.put("images", product.getImages());
        return res;
    }

    // ─────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────

    // Pehle jaisa hi dhundo (purane products ke liye), nahi mila to CAPITAL me try karo (naye SKU capital me save hote hain)
    private Optional<Quickcollection> find(String productId) {
        if (productId == null || productId.isBlank()) {
            return Optional.empty();
        }
        String id = productId.trim();
        Optional<Quickcollection> exact = repo.findByProductId(id);
        if (exact.isPresent()) {
            return exact;
        }
        return repo.findByProductId(id.toUpperCase());
    }

    private Map<String, Object> success(String message, Quickcollection product) {
        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("message", message);
        res.put("product", product);
        return res;
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> res = new HashMap<>();
        res.put("status", "error");
        res.put("code", 400);
        res.put("message", message);
        return res;
    }

    private Map<String, Object> notFound(String message) {
        Map<String, Object> res = new HashMap<>();
        res.put("status", "error");
        res.put("code", 404);
        res.put("message", message);
        return res;
    }
}