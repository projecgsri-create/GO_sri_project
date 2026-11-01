package com.project.project1.Quick_sri;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Sort;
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

    @Autowired
    private QuicksriRepositoy repo;

    // ─────────────────────────────────────────────
    // PRODUCT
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
    // IMAGES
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
    // Helper: service ke "error" result ko sahi HTTP status me badalta hai (400 ya
    // 404)
    // ─────────────────────────────────────────────
    private ResponseEntity<Map<String, Object>> respond(Map<String, Object> result) {
        if ("error".equals(result.get("status"))) {
            int code = result.get("code") instanceof Integer c ? c : 400;
            return ResponseEntity.status(code).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "show the all data in the array with totale count of database ")
    @GetMapping("/quick/produects/array")
    public Map<String, Object> show_all_Data() {

        List<Quickcollection> data = repo.findAll(Sort.by(Sort.Direction.DESC, "CreateAt"));
        List<Quickcollection> products = data.stream().toList();

        Map<String, Object> res = new LinkedHashMap<>();

        res.put("succesfull show the  data ", "all data ");
        res.put("status", "success");
        res.put("totalInDatabase", data.size());
        res.put("returnedCount", data.size());
        res.put("products", products);
        return res;

    }

    private final Map<String, Map<String, Map<String, Object>>> carts = new ConcurrentHashMap<>();

    @Operation(summary = "Add the product in the cart ")
    @PostMapping("/quick/cart")
    public ResponseEntity<Map<String, Object>> addToCart(
            @RequestParam("productId") String productId,
            @RequestParam("productName") String productName,
            @RequestParam(value = "quantity", defaultValue = "1") int quantity,
            Principal principal) {

        if (principal == null) {
            return cartError(401, "Login required");
        }
        if (isBlank(productId) || isBlank(productName)) {
            return cartError(400, "productId and productName are required");
        }
        if (quantity < 1) {
            return cartError(400, "quantity must be at least 1");
        }

        // Product database se lo
        Optional<Quickcollection> found = ser.getProduct(productId);
        if (found.isEmpty()) {
            return cartError(404, "Product not found: " + productId.trim());
        }
        Quickcollection p = found.get();

        // productName us productId ke naam se match hona chahiye
        String actualName = p.getProductName() == null ? "" : p.getProductName().trim();
        if (!actualName.equalsIgnoreCase(productName.trim())) {
            return cartError(400, "productId and productName do not match. This productId belongs to: " + actualName);
        }
        if (!p.isActive()) {
            return cartError(400, "This product is currently not available");
        }

        Map<String, Map<String, Object>> cart = carts.computeIfAbsent(principal.getName(), k -> new LinkedHashMap<>());
        synchronized (cart) {
            Map<String, Object> existing = cart.get(p.getProductId());
            int newQty = quantity + (existing == null ? 0 : ((Number) existing.get("quantity")).intValue());

            if (newQty > p.getStock()) {
                int inCart = newQty - quantity;
                return cartError(400, "Only " + p.getStock() + " in stock"
                        + (inCart > 0 ? " (you already have " + inCart + " in cart)" : ""));
            }

            Map<String, Object> item = existing != null ? existing : new LinkedHashMap<>();
            fillCartItem(item, p, newQty);
            cart.put(p.getProductId(), item);

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", "success");
            res.put("message",
                    existing == null ? "Product added to cart" : "Product already in cart: quantity updated");
            res.put("cart", snapshot(cart));
            res.put("cartItems", cart.size());
            res.put("cartQuantity", totalQuantity(cart));
            return ResponseEntity.ok(res);
        }
    }

    @Operation(summary = "BUY: cart API me store hua Map dikhata hai, saare products ka price jod kar bill banata hai. "
            + "clearCart=true dene par bill ke baad cart khali ho jata hai (default false)")
    @PostMapping("/quick/buy")
    public ResponseEntity<Map<String, Object>> buy(
            @RequestParam(value = "clearCart", defaultValue = "false") boolean clearCart,
            Principal principal) {

        if (principal == null) {
            return cartError(401, "Login required");
        }
        Map<String, Map<String, Object>> cart = carts.get(principal.getName());
        if (cart == null) {
            return cartError(400, "Cart is empty. Pehle /quick/cart se product add karo");
        }

        synchronized (cart) {
            if (cart.isEmpty()) {
                return cartError(400, "Cart is empty. Pehle /quick/cart se product add karo");
            }

            // 1) Har product ko database se dobara check karo (hide hua? stock kam hua?)
            Map<String, Quickcollection> live = new LinkedHashMap<>();
            List<String> problems = new ArrayList<>();
            for (Map<String, Object> item : cart.values()) {
                String pid = String.valueOf(item.get("productId"));
                String name = String.valueOf(item.get("productName"));
                int qty = ((Number) item.get("quantity")).intValue();

                Optional<Quickcollection> found = ser.getProduct(pid);
                if (found.isEmpty() || !found.get().isActive()) {
                    problems.add(name + " (" + pid + "): ab available nahi hai");
                } else if (qty > found.get().getStock()) {
                    problems.add(name + " (" + pid + "): sirf " + found.get().getStock()
                            + " stock bacha hai, cart me " + qty);
                } else {
                    live.put(pid, found.get());
                }
            }
            if (!problems.isEmpty()) {
                Map<String, Object> err = new LinkedHashMap<>();
                err.put("status", "error");
                err.put("message", "Cart ke kuch products buy nahi ho sakte");
                err.put("problems", problems);
                err.put("cart", snapshot(cart));
                return ResponseEntity.status(400).body(err);
            }

            // 2) Bill banao (BigDecimal se, taaki paise ka hisaab bilkul sahi aaye)
            List<Map<String, Object>> lines = new ArrayList<>();
            BigDecimal totalMrp = BigDecimal.ZERO;
            BigDecimal totalAmount = BigDecimal.ZERO;
            int totalQty = 0;

            for (Map<String, Object> item : cart.values()) {
                Quickcollection p = live.get(String.valueOf(item.get("productId")));
                int qty = ((Number) item.get("quantity")).intValue();
                boolean priceChanged = Double.compare(((Number) item.get("price")).doubleValue(), p.getPrice()) != 0;

                fillCartItem(item, p, qty); // cart Map ko latest price/offer se update

                BigDecimal q = BigDecimal.valueOf(qty);
                BigDecimal lineMrp = money(p.getMrp()).multiply(q);
                BigDecimal linePrice = money(p.getPrice()).multiply(q);

                Map<String, Object> line = new LinkedHashMap<>(item);
                line.put("lineMrp", lineMrp.doubleValue());
                line.put("linePrice", linePrice.doubleValue());
                line.put("lineSaving", lineMrp.subtract(linePrice).doubleValue());
                if (priceChanged) {
                    line.put("priceChanged", true); // cart me add karne ke baad price badal gaya tha
                }
                lines.add(line);

                totalMrp = totalMrp.add(lineMrp);
                totalAmount = totalAmount.add(linePrice);
                totalQty += qty;
            }

            BigDecimal savings = totalMrp.subtract(totalAmount);
            int overallPercent = totalMrp.signum() > 0
                    ? savings.multiply(BigDecimal.valueOf(100)).divide(totalMrp, 0, RoundingMode.HALF_UP).intValue()
                    : 0;

            LocalDateTime now = LocalDateTime.now();
            Map<String, Object> bill = new LinkedHashMap<>();
            bill.put("billNo", "BILL-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "-"
                    + ThreadLocalRandom.current().nextInt(1000, 10000));
            bill.put("billDate", now.toString());
            bill.put("customer", principal.getName());
            bill.put("items", lines);
            bill.put("totalItems", lines.size());
            bill.put("totalQuantity", totalQty);
            bill.put("totalMrp", totalMrp.doubleValue());
            bill.put("totalSavings", savings.doubleValue());
            bill.put("overallDiscountPercent", overallPercent);
            bill.put("totalAmount", totalAmount.doubleValue());

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("status", "success");
            res.put("message", "Bill generated");
            res.put("cart", snapshot(cart)); // cart API me store hua Map
            res.put("bill", bill);

            if (clearCart) {
                cart.clear();
                res.put("cartCleared", true);
            }
            return ResponseEntity.ok(res);
        }
    }

    // ── cart helpers ─────────────────────────────

    // Product ka data (id, name, MRP, price, offer) cart item Map me bharta hai
    private static void fillCartItem(Map<String, Object> item, Quickcollection p, int quantity) {
        item.put("productId", p.getProductId());
        item.put("productName", p.getProductName());
        item.put("unit", p.getUnit());
        item.put("mrp", p.getMrp());
        item.put("price", p.getPrice());
        item.put("offer", p.getDiscountLabel()); // jaise "10% OFF" (offer nahi hai to khali)
        item.put("discountPercent", p.getDiscountPercent());
        item.put("quantity", quantity);
    }

    // Response me bhejne ke liye cart ki copy (taaki dusre request ke saath takrav
    // na ho)
    private static Map<String, Map<String, Object>> snapshot(Map<String, Map<String, Object>> cart) {
        Map<String, Map<String, Object>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Object>> e : cart.entrySet()) {
            copy.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
        }
        return copy;
    }

    private static int totalQuantity(Map<String, Map<String, Object>> cart) {
        int total = 0;
        for (Map<String, Object> item : cart.values()) {
            total += ((Number) item.get("quantity")).intValue();
        }
        return total;
    }

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private ResponseEntity<Map<String, Object>> cartError(int code, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", "error");
        res.put("message", message);
        return ResponseEntity.status(code).body(res);
    }
}
