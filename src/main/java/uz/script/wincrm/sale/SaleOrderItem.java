package uz.script.wincrm.sale;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;
import uz.script.wincrm.clients.Client;
import uz.script.wincrm.filial.FilialScopedEntity;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.GoodsCategory;
import uz.script.wincrm.users.User;
import uz.script.wincrm.utils.TableName;
import uz.script.wincrm.steklopaket.SteklopaketFormula;
import uz.script.wincrm.warehouse.Warehouse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SuperBuilder
@Table(name = TableName.SALE_ORDER_ITEMS)
@SQLRestriction("status <> 'DELETED'")
public class SaleOrderItem extends FilialScopedEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_order_id")
    private SaleOrder saleOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goods_id")
    private Goods goods;

    @Column(nullable = false)
    private BigDecimal priceCost;

    @Column(nullable = false)
    private BigDecimal priceSelling;

    @Column(precision = 38, scale = 4)
    private BigDecimal width;

    @Column(precision = 38, scale = 4)
    private BigDecimal height;

    @Column(nullable = false, precision = 38, scale = 4)
    private BigDecimal count;

    /** Buyurtmada tanlangan kesuv qalinligi, mm; null - sozlamadagi qiymat. */
    @Column(name = "cut_kerf_mm", precision = 6, scale = 2)
    private BigDecimal cutKerfMm;

    /** Bo'lakni 90° burish mumkinmi; null - mumkin. */
    @Column(name = "cut_allow_rotate")
    private Boolean cutAllowRotate;

    /** Foydali qoldiqning minimal tomoni, sm. Optimizatsiyada foydalanuvchi yozadi. */
    @Column(name = "cut_min_remnant_cm", precision = 8, scale = 2)
    private BigDecimal cutMinRemnantCm;

    /** Shu qatorni qaysi list turlaridan kesish mumkin. Vergul bilan: "12,15,18". */
    @Column(name = "cut_candidate_goods_ids", length = 1000)
    private String cutCandidateGoodsIds;

    /** Kesish kategoriyasi: optimizatsiya shu kategoriyadagi listlardan o‘lcham bo‘yicha tanlaydi. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cut_category_id")
    private GoodsCategory cutCategory;

    /** Steklo paket qavati. 2 yoki 3. Metr — to‘liq perimetr, summa — kv.m × narx. */
    @Column(name = "glass_layers")
    private Integer glassLayers;

    /** Distansion ramka kengligi, mm. Faqat steklo paket. */
    @Column(name = "spacer_width_mm")
    private Integer spacerWidthMm;

    /** Ikkilamchi germetik chuqurligi a, mm. Faqat steklo paket. */
    @Column(name = "sealant_depth_mm")
    private Integer sealantDepthMm;

    /** Formula bo'yicha steklopaket. Soni — paket donasi, narx muhrlangan. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "formula_id")
    private SteklopaketFormula formula;

    @Column(name = "formula_name")
    private String formulaName;

    /** Paket metri. Kesish metri emas. */
    @Column(name = "package_meters", precision = 38, scale = 4)
    private BigDecimal packageMeters;

    /** Metr tarifi, buyurtma valyutasida. */
    @Column(name = "meter_price", precision = 38, scale = 4)
    private BigDecimal meterPrice;

    @Column(name = "glass_amount", precision = 38, scale = 2)
    private BigDecimal glassAmount;

    /** Oyna qatlamlari kv narxi, formula tartibida, vergul bilan. Bo'sh — qatlamlarga bo'linmagan eski summa. */
    @Column(name = "glass_layer_prices", length = 500)
    private String glassLayerPrices;

    @Column(name = "assembly_amount", precision = 38, scale = 2)
    private BigDecimal assemblyAmount;

    /** Shatlanka chizmasi (JSON, ShatlankaMath.Drawing). Bo'sh — shatlanka yo'q. */
    @Column(name = "shatlanka", columnDefinition = "text")
    private String shatlanka;

    /** Oxirgi hisob qatorlari (JSON), ko'rsatish uchun. */
    @Column(name = "shatlanka_calc", columnDefinition = "text")
    private String shatlankaCalc;

    @Column(name = "shatlanka_meters", precision = 38, scale = 4)
    private BigDecimal shatlankaMeters;

    /** Buyurtma valyutasida. Qator narxiga kiradi: (oyna + yig'ish + shatlanka) / dona. */
    @Column(name = "shatlanka_amount", precision = 38, scale = 2)
    private BigDecimal shatlankaAmount;

    /** Oyna qatlamlari qalinligi yig'indisi, mm. */
    @Column(name = "glass_thickness_mm", precision = 8, scale = 2)
    private BigDecimal glassThicknessMm;

    /** Rahbar metr narxini qo'lda o'zgartirganda sabab. */
    @Column(name = "price_note", length = 500)
    private String priceNote;

    @Column(nullable = false)
    private LocalDateTime arrivalDate;

    public boolean glassPackage() {
        return glassLayers != null && (glassLayers == 2 || glassLayers == 3);
    }

    /** 2 × (eni + bo‘yi) × dona / 100. To‘liq perimetr, qavatga bo‘linmaydi. */
    public BigDecimal packageMeters() {
        if (!glassPackage() || width == null || height == null || count == null
                || width.signum() <= 0 || height.signum() <= 0 || count.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal pieces = count.multiply(BigDecimal.valueOf(10_000))
                .divide(width.multiply(height), 6, RoundingMode.HALF_UP);
        return width.add(height)
                .multiply(BigDecimal.valueOf(2))
                .multiply(pieces)
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
    }

    public boolean formulaPackage() {
        return formula != null || (formulaName != null && !formulaName.isBlank() && packageMeters != null);
    }

    public BigDecimal lineAmount() {
        if (formulaPackage() && (glassAmount != null || assemblyAmount != null)) {
            BigDecimal glass = glassAmount != null ? glassAmount : BigDecimal.ZERO;
            BigDecimal assembly = assemblyAmount != null ? assemblyAmount : BigDecimal.ZERO;
            return glass.add(assembly);
        }
        BigDecimal price = priceSelling != null ? priceSelling : BigDecimal.ZERO;
        BigDecimal qty = count != null ? count : BigDecimal.ZERO;
        return qty.multiply(price);
    }
}
