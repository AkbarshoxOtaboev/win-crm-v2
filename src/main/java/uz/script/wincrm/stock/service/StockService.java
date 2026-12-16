package uz.script.wincrm.stock.service;

import uz.script.wincrm.stock.response.StockResponse;

import java.math.BigDecimal;
import java.util.List;

public interface StockService {

    StockResponse findById(Long id);

    List<StockResponse> fetchAll();

    List<StockResponse> fetchByWarehouseId(Long warehouseId);

    List<StockResponse> fetchByGoodsId(Long goodsId);

    /**
     * Omborga mahsulot kirim. count — asosiy ombor miqdori (WINDOW: kv.m),
     * pieceCount — dona (WINDOW uchun alohida; null bo'lsa count olinadi).
     */
    default void increaseStock(Long goodsId, Long warehouseId, BigDecimal count, BigDecimal pieceCount) {
        increaseStock(goodsId, warehouseId, count, pieceCount, null, null, null);
    }

    /**
     * unitCost — kirim narxi (1 birlik uchun). null bo'lsa mavjud o'rtacha narx saqlanadi
     * (yangi qoldiq uchun tovarning tannarxi olinadi).
     */
    default void increaseStock(Long goodsId, Long warehouseId, BigDecimal count, BigDecimal pieceCount, BigDecimal unitCost) {
        increaseStock(goodsId, warehouseId, count, pieceCount, unitCost, null, null);
    }

    void increaseStock(
            Long goodsId,
            Long warehouseId,
            BigDecimal count,
            BigDecimal pieceCount,
            BigDecimal unitCost,
            Long warehouseOrderId,
            Long saleOrderId
    );

    default void increaseStock(Long goodsId, Long warehouseId, BigDecimal count) {
        increaseStock(goodsId, warehouseId, count, count);
    }

    BigDecimal getAvailableStock(Long goodsId, Long warehouseId);

    /**
     * Ombordagi o'rtacha kelgan narx so‘mda (import boj/yo‘l ulushi bilan).
     * Qoldiq/kirim bo'lmasa null.
     */
    BigDecimal getUnitCost(Long goodsId, Long warehouseId);

    /**
     * Barcha goodsId:warehouseId juftliklari uchun import ulushli o'rtacha tannarx (so‘mda).
     * Foyda hisoboti kabi ommaviy hisoblar uchun bir marta chaqiriladi.
     */
    java.util.Map<String, BigDecimal> landedUnitCostsByKey();

    default void decreaseStock(Long goodsId, Long warehouseId, BigDecimal count, BigDecimal pieceCount) {
        decreaseStock(goodsId, warehouseId, count, pieceCount, null, null);
    }

    void decreaseStock(
            Long goodsId,
            Long warehouseId,
            BigDecimal count,
            BigDecimal pieceCount,
            Long warehouseOrderId,
            Long saleOrderId
    );

    default void decreaseStock(Long goodsId, Long warehouseId, BigDecimal count) {
        decreaseStock(goodsId, warehouseId, count, null);
    }

    void delete(Long id);
}
