package uz.script.wincrm.sale.mapper;

import org.springframework.stereotype.Component;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.GoodsCategory;
import uz.script.wincrm.goods.enums.Type;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.dto.SaleOrderItemDTO;
import uz.script.wincrm.sale.response.SaleOrderItemResponse;
import uz.script.wincrm.steklopaket.SteklopaketMath;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class SaleOrderItemMapper {

    public SaleOrderItem toEntity(SaleOrderItemDTO dto) {
        if (dto == null) {
            return null;
        }
        return SaleOrderItem.builder()
                .priceCost(dto.getPriceCost())
                .priceSelling(dto.getPriceSelling())
                .width(dto.getWidth())
                .height(dto.getHeight())
                .count(dto.getCount())
                .cutKerfMm(dto.getCutKerfMm())
                .cutAllowRotate(dto.getCutAllowRotate())
                .cutMinRemnantCm(dto.getCutMinRemnantCm())
                .cutCandidateGoodsIds(cleanCandidates(dto.getCutCandidateGoodsIds()))
                .cutCategory(categoryRef(dto.getCutCategoryId()))
                .glassLayers(normalizeLayers(dto.getGlassLayers()))
                .spacerWidthMm(packageMeasure(dto.getGlassLayers(), dto.getSpacerWidthMm(), 16))
                .sealantDepthMm(packageMeasure(dto.getGlassLayers(), dto.getSealantDepthMm(), 5))
                .arrivalDate(dto.getArrivalDate())
                .build();
    }

    public void updateEntity(SaleOrderItem entity, SaleOrderItemDTO dto) {
        if (dto.getPriceCost() != null) {
            entity.setPriceCost(dto.getPriceCost());
        }
        if (dto.getPriceSelling() != null) {
            entity.setPriceSelling(dto.getPriceSelling());
        }
        if (dto.getWidth() != null) {
            entity.setWidth(dto.getWidth());
        }
        if (dto.getHeight() != null) {
            entity.setHeight(dto.getHeight());
        }
        if (dto.getCount() != null) {
            entity.setCount(dto.getCount());
        }
        if (dto.getArrivalDate() != null) {
            entity.setArrivalDate(dto.getArrivalDate());
        }
        if (dto.getCutKerfMm() != null) {
            entity.setCutKerfMm(dto.getCutKerfMm());
        }
        if (dto.getCutAllowRotate() != null) {
            entity.setCutAllowRotate(dto.getCutAllowRotate());
        }
        if (dto.getCutMinRemnantCm() != null) {
            entity.setCutMinRemnantCm(dto.getCutMinRemnantCm());
        }
        if (dto.getCutCandidateGoodsIds() != null) {
            entity.setCutCandidateGoodsIds(cleanCandidates(dto.getCutCandidateGoodsIds()));
        }
        if (dto.getCutCategoryId() != null) {
            entity.setCutCategory(dto.getCutCategoryId() <= 0 ? null : categoryRef(dto.getCutCategoryId()));
        }
        if (dto.getGlassLayers() != null) {
            entity.setGlassLayers(normalizeLayers(dto.getGlassLayers()));
            if (entity.glassPackage()) {
                entity.setSpacerWidthMm(packageMeasure(entity.getGlassLayers(), dto.getSpacerWidthMm(), 16));
                entity.setSealantDepthMm(packageMeasure(entity.getGlassLayers(), dto.getSealantDepthMm(), 5));
            }
        }
    }

    private Integer packageMeasure(Integer layers, Integer value, int fallback) {
        if (normalizeLayers(layers) == null) {
            return null;
        }
        if (value == null || value <= 0) {
            return fallback;
        }
        return value;
    }

    private Integer normalizeLayers(Integer layers) {
        if (layers == null || (layers != 2 && layers != 3)) {
            return null;
        }
        return layers;
    }

    private String cleanCandidates(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String cleaned = raw.replaceAll("[^0-9,]", "");
        return cleaned.isBlank() ? null : cleaned;
    }

    private GoodsCategory categoryRef(Long id) {
        if (id == null || id <= 0) {
            return null;
        }
        GoodsCategory category = new GoodsCategory();
        category.setId(id);
        return category;
    }

    public SaleOrderItemResponse toResponse(SaleOrderItem entity) {
        if (entity == null) {
            return null;
        }
        return SaleOrderItemResponse.builder()
                .id(entity.getId())
                .warehouseId(entity.getWarehouse() != null ? entity.getWarehouse().getId() : null)
                .warehouseName(entity.getWarehouse() != null ? entity.getWarehouse().getName() : null)
                .saleOrderId(entity.getSaleOrder() != null ? entity.getSaleOrder().getId() : null)
                .orderNumber(entity.getSaleOrder() != null ? entity.getSaleOrder().orderNumber() : null)
                .clientId(entity.getClient() != null ? entity.getClient().getId() : null)
                .clientFullName(entity.getClient() != null ? entity.getClient().getFullName() : null)
                .goodsId(entity.getGoods() != null ? entity.getGoods().getId() : null)
                .goodsName(entity.getGoods() != null ? entity.getGoods().getName() : null)
                .priceCost(entity.getPriceCost())
                .priceSelling(entity.getPriceSelling())
                .width(entity.getWidth())
                .height(entity.getHeight())
                .count(entity.getCount())
                .weightKg(weightKg(entity))
                .cutKerfMm(entity.getCutKerfMm())
                .cutAllowRotate(entity.getCutAllowRotate())
                .cutMinRemnantCm(entity.getCutMinRemnantCm())
                .cutCandidateGoodsIds(entity.getCutCandidateGoodsIds())
                .cutCategoryId(entity.getCutCategory() != null ? entity.getCutCategory().getId() : null)
                .glassLayers(entity.getGlassLayers())
                .spacerWidthMm(entity.getSpacerWidthMm())
                .sealantDepthMm(entity.getSealantDepthMm())
                .formulaId(entity.getFormula() != null ? entity.getFormula().getId() : null)
                .formulaName(entity.getFormulaName())
                .packageMeters(entity.getPackageMeters())
                .meterPrice(entity.getMeterPrice())
                .glassAmount(entity.getGlassAmount())
                .glassLayerPrices(SteklopaketMath.parsePrices(entity.getGlassLayerPrices()))
                .assemblyAmount(entity.getAssemblyAmount())
                .shatlanka(entity.getShatlanka())
                .shatlankaCalc(entity.getShatlankaCalc())
                .shatlankaMeters(entity.getShatlankaMeters())
                .shatlankaAmount(entity.getShatlankaAmount())
                .glassThicknessMm(entity.getGlassThicknessMm())
                .priceNote(entity.getPriceNote())
                .arrivalDate(entity.getArrivalDate())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdUsername(entity.getCreatedUsername())
                .build();
    }

    /** WINDOW: vazn = kv.m (count) × 1 m² vazni. */
    private BigDecimal weightKg(SaleOrderItem entity) {
        if (entity.getFormula() != null && entity.getWidth() != null && entity.getHeight() != null
                && entity.getCount() != null && entity.getGlassThicknessMm() != null) {
            BigDecimal area = entity.getWidth().multiply(entity.getHeight())
                    .multiply(entity.getCount())
                    .divide(BigDecimal.valueOf(10000), 6, RoundingMode.HALF_UP);
            return area.multiply(entity.getGlassThicknessMm()).multiply(new BigDecimal("2.5"))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        Goods goods = entity.getGoods();
        if (goods == null || goods.getType() != Type.WINDOW) {
            return null;
        }
        BigDecimal kvm = entity.getCount();
        if (kvm == null || kvm.signum() <= 0) {
            return null;
        }
        if (entity.glassPackage()) {
            BigDecimal layers = BigDecimal.valueOf(entity.getGlassLayers());
            BigDecimal thickness = goods.getThickness();
            if (thickness != null && thickness.signum() > 0) {
                return kvm.multiply(layers).multiply(thickness).multiply(new BigDecimal("2.5"))
                        .setScale(2, RoundingMode.HALF_UP);
            }
        }
        BigDecimal per = goods.getWeightPerSqm();
        if (per == null || per.signum() <= 0) {
            return null;
        }
        if (entity.glassPackage()) {
            kvm = kvm.multiply(BigDecimal.valueOf(entity.getGlassLayers()));
        }
        return kvm.multiply(per).setScale(2, RoundingMode.HALF_UP);
    }
}