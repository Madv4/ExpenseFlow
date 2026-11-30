package com.expenseflow.repository;

import com.expenseflow.entity.Category;
import com.expenseflow.enums.TransactionType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {
  Optional<Category> findByIdAndUserId(Long id, Long userId);

  List<Category> findAllByUserIdOrderByNameAsc(Long userId);

  @Query(
      "select count(c)>0 from Category c where c.userId=:userId and c.type=:type and"
          + " lower(trim(c.name))=lower(trim(:name)) and (:exceptId is null or c.id<>:exceptId)")
  boolean duplicate(
      @Param("userId") Long userId,
      @Param("type") TransactionType type,
      @Param("name") String name,
      @Param("exceptId") Long exceptId);
}
