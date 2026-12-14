package uz.script.wincrm.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.SQLRestriction;
import uz.script.wincrm.utils.BaseEntity;
import uz.script.wincrm.utils.TableName;

/**
 * Import xarajati turi (Yo'l haqi, Boj yoki qo'lda qo'shilgan).
 * Global (filial filter yo'q) — eski yozuvlar ManyToOne orqali ishonchli yuklanadi.
 * {@code visible=false} — import modalida ko'rinmaydi, lekin eski yozuvlar saqlanadi.
 */
@Entity
@Table(name = TableName.IMPORT_EXPENSE_TYPE)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@SQLRestriction("status <> 'DELETED'")
public class ImportExpenseType extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String name;

    /** Seed: ROAD / DUTY. Qo'lda qo'shilganlarda null. */
    @Column(length = 20)
    private String code;

    /** Import yaratish modalida ko'rsatilsinmi. */
    @Column(nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private boolean visible = true;
}
