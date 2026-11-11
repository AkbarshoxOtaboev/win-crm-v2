package uz.script.wincrm.goods.mapper;

import org.springframework.stereotype.Component;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.GoodsCategory;
import uz.script.wincrm.goods.GoodsGroup;
import uz.script.wincrm.goods.UnitType;
import uz.script.wincrm.goods.dto.GoodsDTO;
import uz.script.wincrm.goods.enums.Type;
import uz.script.wincrm.goods.response.GoodsResponse;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;

@Component
public class GoodsMapper {

    public Goods toEntity(GoodsDTO dto, GoodsGroup goodsGroup, GoodsCategory category, UnitType unitType, String photoPath) {
        return Goods.builder()
                .name(dto.getName())
                .goodsGroup(goodsGroup)
                .category(category)
                .unitType(unitType)
                .type(dto.getType())
                .priceCost(dto.getPriceCost() != null ? dto.getPriceCost() : BigDecimal.ZERO)
                .priceSelling(dto.getPriceSelling() != null ? dto.getPriceSelling() : BigDecimal.ZERO)
                .priceCurrency(dto.getPriceCurrency() != null ? dto.getPriceCurrency() : Currency.BASE)
                .barcode(dto.getBarcode())
                .maxDiscountPercent(dto.getMaxDiscountPercent())
                .minQuantity(dto.getMinQuantity())
                .minPieceQuantity(dto.getType() == Type.WINDOW ? dto.getMinPieceQuantity() : null)
                .width(dto.getType() == Type.WINDOW ? dto.getWidth() : null)
                .height(dto.getType() == Type.WINDOW ? dto.getHeight() : null)
                .thickness(dto.getType() == Type.WINDOW ? dto.getThickness() : null)
                .weightPerSqm(dto.getType() == Type.WINDOW ? dto.getWeightPerSqm() : null)
                .lengthMm(dto.getType() == Type.WINDOW ? null : dto.getLengthMm())
                .photo(photoPath)
                .status(Status.ACTIVE)
                .build();
    }

    public void updateEntity(Goods goods, GoodsDTO dto, GoodsGroup goodsGroup, UnitType unitType, String photoPath) {
        goods.setName(dto.getName());
        goods.setGoodsGroup(goodsGroup);
        goods.setUnitType(unitType);
        if (dto.getType() != null) {
            goods.setType(dto.getType());
        }
        if (dto.getPriceCost() != null) {
            goods.setPriceCost(dto.getPriceCost());
        }
        if (dto.getPriceSelling() != null) {
            goods.setPriceSelling(dto.getPriceSelling());
        }
        if (dto.getPriceCurrency() != null) {
            goods.setPriceCurrency(dto.getPriceCurrency());
        }
        goods.setBarcode(dto.getBarcode());
        if (dto.getMaxDiscountPercent() != null) {
            goods.setMaxDiscountPercent(dto.getMaxDiscountPercent());
        }
        goods.setMinQuantity(dto.getMinQuantity());
        if (dto.getType() == Type.WINDOW) {
            goods.setMinPieceQuantity(dto.getMinPieceQuantity());
            goods.setWidth(dto.getWidth());
            goods.setHeight(dto.getHeight());
            goods.setThickness(dto.getThickness());
            goods.setWeightPerSqm(dto.getWeightPerSqm());
            goods.setLengthMm(null);
        } else {
            goods.setLengthMm(dto.getLengthMm());
            goods.setMinPieceQuantity(null);
            goods.setWidth(null);
            goods.setHeight(null);
            goods.setThickness(null);
            goods.setWeightPerSqm(null);
        }
        if (photoPath != null) {
            goods.setPhoto(photoPath);
        }
    }

    public GoodsResponse toResponse(Goods goods) {
        return GoodsResponse.builder()
                .id(goods.getId())
                .name(goods.getName())
                .goodsGroupId(goods.getGoodsGroup() != null ? goods.getGoodsGroup().getId() : null)
                .goodsGroupName(goods.getGoodsGroup() != null ? goods.getGoodsGroup().getName() : null)
                .categoryId(goods.getCategory() != null ? goods.getCategory().getId() : null)
                .categoryName(goods.getCategory() != null ? goods.getCategory().getName() : null)
                .unitTypeId(goods.getUnitType() != null ? goods.getUnitType().getId() : null)
                .unitTypeName(goods.getUnitType() != null ? goods.getUnitType().getName() : null)
                .type(goods.getType())
                .typeLabel(goods.getType() != null ? goods.getType().getLabel() : null)
                .priceCost(goods.getPriceCost())
                .priceSelling(goods.getPriceSelling())
                .priceCurrency(goods.getPriceCurrency())
                .barcode(goods.getBarcode())
                .maxDiscountPercent(goods.getMaxDiscountPercent())
                .minQuantity(goods.getMinQuantity())
                .minPieceQuantity(goods.getMinPieceQuantity())
                .width(goods.getWidth())
                .height(goods.getHeight())
                .thickness(goods.getThickness())
                .weightPerSqm(goods.getWeightPerSqm())
                .lengthMm(goods.getLengthMm())
                .photo(goods.getPhoto())
                .status(goods.getStatus())
                .createdAt(goods.getCreatedAt())
                .updatedAt(goods.getUpdatedAt())
                .createdUsername(goods.getCreatedUsername())
                .build();
    }
}