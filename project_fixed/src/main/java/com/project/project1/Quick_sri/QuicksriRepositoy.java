package com.project.project1.Quick_sri;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface QuicksriRepositoy extends MongoRepository<Quickcollection, String> {

    // ───── Pehle se the ─────
    Optional<Quickcollection> findByProductId(String productId);

    boolean existsByProductId(String productId);

    List<Quickcollection> findByCategoryIgnoreCase(String category, Sort sort);

    // ───── Naye: SKU ─────
    Optional<Quickcollection> findBySkuCode(String skuCode);

    boolean existsBySkuCode(String skuCode);

    // ───── Naye: active products ─────
    // "active != false" isliye, taaki purane products jinme "active" field hi nahi hai wo bhi aa jayein
    List<Quickcollection> findByActiveNot(boolean active, Sort sort);

    List<Quickcollection> findByActiveNotAndCategoryIgnoreCase(boolean active, String category, Sort sort);

    default List<Quickcollection> findAllActive(Sort sort) {
        return findByActiveNot(false, sort);
    }

    default List<Quickcollection> findAllActiveByCategory(String category, Sort sort) {
        return findByActiveNotAndCategoryIgnoreCase(false, category, sort);
    }

    // ───── Naye: search (name / brand / SKU me, chhote-bade letters ka farak nahi) ─────
    // regex parameter service se Pattern.quote() karke aata hai, isliye user ka text safe hai
    @Query("{ $or: [ { productName: { $regex: ?0, $options: 'i' } },"
            + " { brand: { $regex: ?0, $options: 'i' } },"
            + " { skuCode: { $regex: ?0, $options: 'i' } } ] }")
    List<Quickcollection> search(String regex, Sort sort);

    @Query("{ active: { $ne: false }, $or: [ { productName: { $regex: ?0, $options: 'i' } },"
            + " { brand: { $regex: ?0, $options: 'i' } },"
            + " { skuCode: { $regex: ?0, $options: 'i' } } ] }")
    List<Quickcollection> searchActive(String regex, Sort sort);

    // ───── Naye: low stock (stock <= lowStockThreshold), sirf active products ─────
    @Query("{ active: { $ne: false }, $expr: { $lte: [ '$stock', '$lowStockThreshold' ] } }")
    List<Quickcollection> findLowStock();
}