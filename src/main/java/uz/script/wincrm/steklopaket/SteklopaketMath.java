package uz.script.wincrm.steklopaket;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Steklopaket hisobi. O'lchamlar santimetrda, natija metr va kv.m.
 * Paket metri = 2 × (eni + bo'yi) / 100 × paketlar soni.
 */
public final class SteklopaketMath {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal TEN_THOUSAND = BigDecimal.valueOf(10_000);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal GLASS_DENSITY = new BigDecimal("2.5");
    private static final BigDecimal DEFAULT_WASTE = new BigDecimal("5");

    private SteklopaketMath() {
    }

    public record Layer(
            SteklopaketLayerType type,
            BigDecimal thicknessMm,
            BigDecimal kvmPrice,
            BigDecimal meterTariff,
            BigDecimal wastePct,
            BigDecimal sealantGramsPerMeter,
            BigDecimal unitCost
    ) {
    }

    public record Result(
            BigDecimal areaM2,
            BigDecimal areaTotal,
            BigDecimal packageMeters,
            BigDecimal meterPrice,
            BigDecimal assemblyAmount,
            BigDecimal glassAmount,
            BigDecimal total,
            BigDecimal weightKg,
            BigDecimal glassThicknessMm,
            int glassLayers,
            BigDecimal chitaMeters,
            BigDecimal sealantKg,
            BigDecimal cost
    ) {
    }

    public static BigDecimal packageMeters(BigDecimal widthCm, BigDecimal heightCm, BigDecimal pieces) {
        return widthCm.add(heightCm)
                .multiply(TWO)
                .multiply(pieces)
                .divide(HUNDRED, 4, RoundingMode.HALF_UP);
    }

    public static Result price(BigDecimal widthCm, BigDecimal heightCm, BigDecimal pieces,
                               List<Layer> layers, boolean chargeGlass) {
        BigDecimal area = widthCm.multiply(heightCm).divide(TEN_THOUSAND, 6, RoundingMode.HALF_UP);
        BigDecimal areaTotal = area.multiply(pieces).setScale(4, RoundingMode.HALF_UP);
        BigDecimal meters = packageMeters(widthCm, heightCm, pieces);
        BigDecimal meterPrice = BigDecimal.ZERO;
        BigDecimal glassAmount = BigDecimal.ZERO;
        BigDecimal glassThick = BigDecimal.ZERO;
        BigDecimal chitaMeters = BigDecimal.ZERO;
        BigDecimal sealantKg = BigDecimal.ZERO;
        BigDecimal cost = BigDecimal.ZERO;
        int glassLayers = 0;
        for (Layer layer : layers) {
            BigDecimal unit = layer.unitCost() != null ? layer.unitCost() : BigDecimal.ZERO;
            if (layer.type() == SteklopaketLayerType.GLASS) {
                glassLayers++;
                if (layer.thicknessMm() != null) {
                    glassThick = glassThick.add(layer.thicknessMm());
                }
                BigDecimal kvm = areaTotal;
                if (chargeGlass && layer.kvmPrice() != null) {
                    glassAmount = glassAmount.add(kvm.multiply(layer.kvmPrice()));
                }
                cost = cost.add(kvm.multiply(unit));
            } else {
                BigDecimal tariff = layer.meterTariff() != null ? layer.meterTariff() : BigDecimal.ZERO;
                meterPrice = meterPrice.add(tariff);
                BigDecimal waste = layer.wastePct() != null ? layer.wastePct() : DEFAULT_WASTE;
                BigDecimal used = meters.multiply(BigDecimal.ONE.add(waste.divide(HUNDRED, 6, RoundingMode.HALF_UP)));
                chitaMeters = chitaMeters.add(used);
                cost = cost.add(used.multiply(unit));
                if (layer.sealantGramsPerMeter() != null && layer.sealantGramsPerMeter().signum() > 0) {
                    BigDecimal kg = meters.multiply(layer.sealantGramsPerMeter())
                            .divide(THOUSAND, 6, RoundingMode.HALF_UP);
                    sealantKg = sealantKg.add(kg);
                }
            }
        }
        BigDecimal assembly = meters.multiply(meterPrice).setScale(2, RoundingMode.HALF_UP);
        glassAmount = glassAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal weight = areaTotal.multiply(glassThick).multiply(GLASS_DENSITY).setScale(2, RoundingMode.HALF_UP);
        return new Result(
                area,
                areaTotal,
                meters,
                meterPrice.setScale(4, RoundingMode.HALF_UP),
                assembly,
                glassAmount,
                glassAmount.add(assembly),
                weight,
                glassThick,
                glassLayers,
                chitaMeters.setScale(4, RoundingMode.HALF_UP),
                sealantKg.setScale(4, RoundingMode.HALF_UP),
                cost.setScale(2, RoundingMode.HALF_UP)
        );
    }
}
