package uz.script.wincrm.expense;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.expense.repository.ImportExpenseTypeRepository;
import uz.script.wincrm.utils.Status;

/**
 * ddl-auto=update mavjud ustunning NOT NULL cheklovini yechmaydi.
 * Enum kind → import_expense_type_id migratsiyasi va seed turlari.
 */
@Component
@Order(0)
@Slf4j
@lombok.RequiredArgsConstructor
public class ImportExpenseSchemaMigrator implements CommandLineRunner {

    @PersistenceContext
    private EntityManager entityManager;

    private final ImportExpenseTypeRepository typeRepository;

    @Override
    @Transactional
    public void run(String @NonNull ... args) {
        dropNotNull("import_expenses", "warehouse_order_item_id");
        dropNotNull("import_expenses", "position_goods_name");
        dropNotNull("import_expense_allocations", "import_expense_id");
        ensureSeedTypes();
        migrateKindToTypeId();
        // Filial filter + null filial_id ManyToOne load xatosini oldini olish
        clearTypeFilialIds();
        ensureVisibleColumnDefault();
        backfillAllocationsFromLegacyItem();
        backfillAllocationGroups();
    }

    private void ensureVisibleColumnDefault() {
        if (!tableExists("import_expense_types") || !columnExists("import_expense_types", "visible")) {
            return;
        }
        int rows = entityManager.createNativeQuery(
                        "UPDATE import_expense_types SET visible = TRUE WHERE visible IS NULL")
                .executeUpdate();
        if (rows > 0) {
            log.info("Backfilled visible=true on {} import_expense_types", rows);
        }
    }

    private void clearTypeFilialIds() {
        if (!tableExists("import_expense_types") || !columnExists("import_expense_types", "filial_id")) {
            return;
        }
        int rows = entityManager.createNativeQuery(
                        "UPDATE import_expense_types SET filial_id = NULL WHERE filial_id IS NOT NULL")
                .executeUpdate();
        if (rows > 0) {
            log.info("Cleared filial_id on {} import_expense_types (global catalog)", rows);
        }
    }

    private void ensureSeedTypes() {
        ensureType("ROAD", "Yo'l haqi");
        ensureType("DUTY", "Boj");
    }

    private void ensureType(String code, String name) {
        if (typeRepository.findByCodeIgnoreCase(code).isPresent()) {
            return;
        }
        if (typeRepository.findFirstByNameIgnoreCaseOrderByIdAsc(name).isPresent()) {
            ImportExpenseType existing = typeRepository.findFirstByNameIgnoreCaseOrderByIdAsc(name).orElseThrow();
            if (existing.getCode() == null) {
                existing.setCode(code);
                typeRepository.save(existing);
            }
            return;
        }
        typeRepository.save(ImportExpenseType.builder()
                .name(name)
                .code(code)
                .visible(true)
                .status(Status.ACTIVE)
                .build());
        log.info("Seeded import expense type {} ({})", name, code);
    }

    private void migrateKindToTypeId() {
        if (!columnExists("import_expenses", "kind") || !columnExists("import_expenses", "import_expense_type_id")) {
            return;
        }
        Long roadId = typeRepository.findByCodeIgnoreCase("ROAD").map(ImportExpenseType::getId).orElse(null);
        Long dutyId = typeRepository.findByCodeIgnoreCase("DUTY").map(ImportExpenseType::getId).orElse(null);
        if (roadId == null || dutyId == null) {
            return;
        }
        int expenses = entityManager.createNativeQuery("""
                UPDATE import_expenses
                SET import_expense_type_id = CASE kind
                    WHEN 'ROAD' THEN :roadId
                    WHEN 'DUTY' THEN :dutyId
                    ELSE import_expense_type_id
                END
                WHERE import_expense_type_id IS NULL AND kind IS NOT NULL
                """)
                .setParameter("roadId", roadId)
                .setParameter("dutyId", dutyId)
                .executeUpdate();
        if (expenses > 0) {
            log.info("Migrated kind→type_id on {} import_expenses", expenses);
        }
        if (columnExists("import_expense_allocations", "kind")
                && columnExists("import_expense_allocations", "import_expense_type_id")) {
            int allocs = entityManager.createNativeQuery("""
                    UPDATE import_expense_allocations
                    SET import_expense_type_id = CASE kind
                        WHEN 'ROAD' THEN :roadId
                        WHEN 'DUTY' THEN :dutyId
                        ELSE import_expense_type_id
                    END
                    WHERE import_expense_type_id IS NULL AND kind IS NOT NULL
                    """)
                    .setParameter("roadId", roadId)
                    .setParameter("dutyId", dutyId)
                    .executeUpdate();
            if (allocs > 0) {
                log.info("Migrated kind→type_id on {} import_expense_allocations", allocs);
            }
        }
        // Hibernate may still require NOT NULL on type_id for new rows; drop legacy NOT NULL on kind if present.
        dropNotNull("import_expenses", "kind");
        dropNotNull("import_expense_allocations", "kind");
    }

    private void dropNotNull(String table, String column) {
        if (!columnExists(table, column)) {
            return;
        }
        java.util.List<?> rows = entityManager.createNativeQuery(
                        "SELECT is_nullable FROM information_schema.columns " +
                                "WHERE table_schema = current_schema() AND table_name = :t AND column_name = :c")
                .setParameter("t", table)
                .setParameter("c", column)
                .getResultList();
        Object nullable = rows.isEmpty() ? null : rows.get(0);
        if (!"NO".equals(nullable)) {
            return;
        }
        entityManager.createNativeQuery("ALTER TABLE " + table + " ALTER COLUMN " + column + " DROP NOT NULL")
                .executeUpdate();
        log.info("Dropped NOT NULL on {}.{}", table, column);
    }

    /** Pozitsiyaga yozilgan eski xarajatni bitta ulush qilib ko'chiradi. */
    private void backfillAllocationsFromLegacyItem() {
        if (!tableExists("import_expense_allocations")) {
            return;
        }
        boolean hasType = columnExists("import_expense_allocations", "import_expense_type_id");
        String typeCol = hasType ? "import_expense_type_id" : "kind";
        String typeSelect = hasType ? "e.import_expense_type_id" : "e.kind";
        int rows = entityManager.createNativeQuery("""
                INSERT INTO import_expense_allocations (
                    import_expense_id, warehouse_order_id, %s, currency,
                    warehouse_order_item_id, amount,
                    position_goods_name, position_width, position_height, position_pieces, position_qty,
                    status, filial_id, created_at, updated_at
                )
                SELECT e.id, e.warehouse_order_id, %s, coalesce(e.currency, 'UZS'),
                       e.warehouse_order_item_id, e.amount,
                       coalesce(e.position_goods_name, ''), e.position_width, e.position_height,
                       e.position_pieces, e.position_qty,
                       'ACTIVE', e.filial_id, now(), now()
                FROM import_expenses e
                WHERE e.warehouse_order_item_id IS NOT NULL
                  AND e.status <> 'DELETED'
                  AND NOT EXISTS (
                      SELECT 1 FROM import_expense_allocations a
                      WHERE a.import_expense_id = e.id AND a.status <> 'DELETED'
                  )
                """.formatted(typeCol, typeSelect)).executeUpdate();
        if (rows > 0) {
            log.info("Backfilled {} legacy import expense allocations", rows);
        }
    }

    /** Eski taqsimotlarga order/type/currency to'ldiradi. */
    private void backfillAllocationGroups() {
        if (!columnExists("import_expense_allocations", "warehouse_order_id")) {
            return;
        }
        boolean hasType = columnExists("import_expense_allocations", "import_expense_type_id")
                && columnExists("import_expenses", "import_expense_type_id");
        if (hasType) {
            int rows = entityManager.createNativeQuery("""
                    UPDATE import_expense_allocations a
                    SET warehouse_order_id = e.warehouse_order_id,
                        import_expense_type_id = coalesce(a.import_expense_type_id, e.import_expense_type_id),
                        currency = coalesce(a.currency, e.currency, 'UZS')
                    FROM import_expenses e
                    WHERE a.import_expense_id = e.id
                      AND (a.warehouse_order_id IS NULL OR a.import_expense_type_id IS NULL OR a.currency IS NULL)
                    """).executeUpdate();
            if (rows > 0) {
                log.info("Filled group keys on {} import expense allocations", rows);
            }
            return;
        }
        int rows = entityManager.createNativeQuery("""
                UPDATE import_expense_allocations a
                SET warehouse_order_id = e.warehouse_order_id,
                    kind = e.kind,
                    currency = coalesce(e.currency, 'UZS')
                FROM import_expenses e
                WHERE a.import_expense_id = e.id
                  AND (a.warehouse_order_id IS NULL OR a.kind IS NULL OR a.currency IS NULL)
                """).executeUpdate();
        if (rows > 0) {
            log.info("Filled group keys on {} import expense allocations", rows);
        }
    }

    private boolean tableExists(String table) {
        return !entityManager.createNativeQuery(
                        "SELECT 1 FROM information_schema.tables " +
                                "WHERE table_schema = current_schema() AND table_name = :t")
                .setParameter("t", table)
                .getResultList()
                .isEmpty();
    }

    private boolean columnExists(String table, String column) {
        return !entityManager.createNativeQuery(
                        "SELECT 1 FROM information_schema.columns " +
                                "WHERE table_schema = current_schema() AND table_name = :t AND column_name = :c")
                .setParameter("t", table)
                .setParameter("c", column)
                .getResultList()
                .isEmpty();
    }
}
