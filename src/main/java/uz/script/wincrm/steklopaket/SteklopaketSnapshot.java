package uz.script.wincrm.steklopaket;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class SteklopaketSnapshot {
    private final Long formulaId;
    private final String formulaName;
    private final Long goodsId;
    private final String goodsName;
    private final BigDecimal width;
    private final BigDecimal height;
    private final BigDecimal pieces;
    private final BigDecimal areaTotal;
    private final BigDecimal packageMeters;
    private final BigDecimal meterPrice;
    private final BigDecimal glassAmount;
    private final BigDecimal assemblyAmount;
    private final BigDecimal total;
    private final BigDecimal unitPrice;
    private final BigDecimal unitCost;
    private final BigDecimal weightKg;
    private final BigDecimal glassThicknessMm;
    private final int glassLayers;
    private final BigDecimal chitaMeters;
    private final BigDecimal sealantKg;
    private final BigDecimal desiccantKg;
    private final String priceNote;
    private final List<String> layerNames;
    /** Oyna qatlamlari kv narxi, formula tartibida. Oyna alohida hisoblanmasa bo'sh. */
    private final List<BigDecimal> glassLayerPrices;
}
