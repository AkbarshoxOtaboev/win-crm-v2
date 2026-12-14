package uz.script.wincrm.expense.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import uz.script.wincrm.expense.ImportExpenseType;

import java.util.List;
import java.util.Optional;

@Repository
public interface ImportExpenseTypeRepository extends JpaRepository<ImportExpenseType, Long> {

    List<ImportExpenseType> findAllByOrderByIdAsc();

    List<ImportExpenseType> findByVisibleTrueOrderByIdAsc();

    Optional<ImportExpenseType> findByCodeIgnoreCase(String code);

    Optional<ImportExpenseType> findFirstByNameIgnoreCaseOrderByIdAsc(String name);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
