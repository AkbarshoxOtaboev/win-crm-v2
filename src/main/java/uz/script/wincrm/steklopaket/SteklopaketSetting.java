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
}
