package uz.script.wincrm.steklopaket;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.utils.BaseEntity;
import uz.script.wincrm.utils.TableName;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Table(name = TableName.STEKLOPAKET_SETTINGS)
public class SteklopaketSetting extends BaseEntity {

    @Column(name = "glass_charged_separately", nullable = false)
    @ColumnDefault("true")
    private boolean glassChargedSeparately = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sealant_goods_id")
    private Goods sealantGoods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "desiccant_goods_id")
    private Goods desiccantGoods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shatlanka_cross_goods_id")
    private Goods crossGoods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shatlanka_tee_goods_id")
    private Goods teeGoods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shatlanka_end_goods_id")
    private Goods endGoods;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shatlanka_screw_goods_id")
    private Goods screwGoods;

    /** Ramkaga shurup bilan mahkamlanganda bir uchga necha dona. */
    @Column(name = "shatlanka_screws_per_end")
    private Integer screwsPerEnd;

    /** Shatlanka kesmasi har uchidan qisqartiriladi (ulagich o'rni), mm. */
    @Column(name = "shatlanka_deduct_mm")
    private Integer shatlankaDeductMm;

    public int screwsPerEndOrDefault() {
        return screwsPerEnd != null && screwsPerEnd > 0 ? screwsPerEnd : 1;
    }

    public int shatlankaDeductOrZero() {
        return shatlankaDeductMm != null && shatlankaDeductMm > 0 ? shatlankaDeductMm : 0;
    }
}
