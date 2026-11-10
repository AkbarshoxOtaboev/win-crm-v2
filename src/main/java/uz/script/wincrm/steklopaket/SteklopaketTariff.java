package uz.script.wincrm.steklopaket;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;
import uz.script.wincrm.clients.ClientGroup;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.utils.BaseEntity;
import uz.script.wincrm.utils.TableName;

import java.math.BigDecimal;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Table(
        name = TableName.STEKLOPAKET_TARIFFS,
        uniqueConstraints = @UniqueConstraint(columnNames = {"chita_goods_id", "client_group_id"})
)
@SQLRestriction("status <> 'DELETED'")
public class SteklopaketTariff extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chita_goods_id", nullable = false)
    private Goods chita;

    /** Bo'sh — standart (Oddiy) tarif. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_group_id")
    private ClientGroup clientGroup;

    @Column(name = "price_per_m", nullable = false, precision = 38, scale = 4)
    private BigDecimal pricePerMeter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;
}
