package uz.script.wincrm.cutting.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.cutting.LinearCutSolver;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.repository.GoodsRepository;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.steklopaket.SteklopaketFormula;
import uz.script.wincrm.steklopaket.SteklopaketFormulaLayer;
import uz.script.wincrm.steklopaket.SteklopaketFormulaRepository;
import uz.script.wincrm.steklopaket.SteklopaketLayerType;
import uz.script.wincrm.steklopaket.ShatlankaMath;
import uz.script.wincrm.steklopaket.SteklopaketPricingService;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Chita va shatlanka tayoqlarini kesish rejasi. Faqat hisob, hech narsa saqlamaydi. */
@Service
@RequiredArgsConstructor
public class LinearCutService {

    /** Bundan qisqa qoldiq chiqindi hisoblanadi. */
    public static final int MIN_REMNANT_MM = 500;

    private final SaleOrderItemRepository itemRepository;
    private final SteklopaketFormulaRepository formulaRepository;
    private final GoodsRepository goodsRepository;
    private final SteklopaketPricingService pricing;

    @Transactional(readOnly = true)
    public List<Group> plan(Long saleOrderId, int kerfMm) {
        Map<String, Group.Builder> groups = new LinkedHashMap<>();
        Long warehouseId = null;
        int itemNo = 0;
        for (SaleOrderItem item : itemRepository.findAllBySaleOrderId(saleOrderId)) {
            if (item.getStatus() != Status.ACTIVE) {
                continue;
            }
            itemNo++;
            if (item.getFormula() == null || item.getWidth() == null || item.getHeight() == null || item.getCount() == null) {
                continue;
            }
            if (warehouseId == null && item.getSaleOrder().getWarehouse() != null) {
                warehouseId = item.getSaleOrder().getWarehouse().getId();
            }
            SteklopaketFormula formula = formulaRepository.findById(item.getFormula().getId()).orElse(null);
            if (formula == null || formula.getLayers() == null) {
                continue;
            }
            int inset = 2 * (item.getSealantDepthMm() != null ? item.getSealantDepthMm() : 0);
            int widthMm = item.getWidth().multiply(BigDecimal.TEN).intValue() - inset;
            int heightMm = item.getHeight().multiply(BigDecimal.TEN).intValue() - inset;
            int packages = item.getCount().setScale(0, RoundingMode.CEILING).intValue();
            for (SteklopaketFormulaLayer layer : formula.getLayers()) {
                Goods chita = layer.getProduct();
                if (layer.getLayerType() != SteklopaketLayerType.CHITA || chita == null) {
                    continue;
                }
                Group.Builder group = groups.computeIfAbsent(groupKey(chita), key -> new Group.Builder(chita));
                for (int i = 0; i < packages; i++) {
                    group.pieces.add(new LinearCutSolver.Piece(widthMm, itemNo));
                    group.pieces.add(new LinearCutSolver.Piece(widthMm, itemNo));
                    group.pieces.add(new LinearCutSolver.Piece(heightMm, itemNo));
                    group.pieces.add(new LinearCutSolver.Piece(heightMm, itemNo));
                }
            }
            if (item.getShatlanka() != null) {
                ShatlankaMath.Drawing drawing = pricing.readShatlanka(item.getShatlanka());
                Goods profile = goodsRepository.findById(drawing.profileId()).orElse(null);
                if (profile != null) {
                    Group.Builder group = groups.computeIfAbsent(groupKey(profile), key -> new Group.Builder(profile));
                    for (int mm : pricing.shatlankaGeometry(item, drawing).piecesMm()) {
                        group.pieces.add(new LinearCutSolver.Piece(mm, itemNo));
                    }
                }
            }
        }
        List<Group> result = new ArrayList<>();
        for (Group.Builder builder : groups.values()) {
            result.add(build(builder, kerfMm, warehouseId));
        }
        return result;
    }

    private Group build(Group.Builder builder, int kerfMm, Long warehouseId) {
        List<Goods> stockGoods = stockGoods(builder.chita);
        List<LinearCutSolver.Stock> stocks = stockGoods.stream()
                .map(g -> new LinearCutSolver.Stock(g.getId(), g.getName(), g.getLengthMm().intValue()))
                .toList();
        LinearCutSolver.Plan plan = LinearCutSolver.solve(builder.pieces, stocks, kerfMm);
        Map<Long, StockUse> uses = new LinkedHashMap<>();
        List<BarView> bars = new ArrayList<>();
        long remnant = 0;
        long waste = 0;
        BigDecimal cost = BigDecimal.ZERO;
        for (LinearCutSolver.Bar bar : plan.bars()) {
            Goods goods = stockGoods.stream().filter(g -> Objects.equals(g.getId(), bar.stock().goodsId())).findFirst().orElseThrow();
            BigDecimal barCost = barCost(goods, warehouseId);
            cost = cost.add(barCost);
            StockUse use = uses.get(goods.getId());
            uses.put(goods.getId(), new StockUse(goods.getId(), goods.getName(), bar.stock().lengthMm(),
                    use != null ? use.count() + 1 : 1, (use != null ? use.cost() : BigDecimal.ZERO).add(barCost)));
            bars.add(new BarView(goods.getName(), bar.stock().lengthMm(),
                    bar.cuts().stream().map(cut -> new Cut(cut.lengthMm(), cut.itemNo())).toList(), bar.restMm()));
            if (bar.restMm() >= MIN_REMNANT_MM) {
                remnant += bar.restMm();
            } else {
                waste += bar.restMm();
            }
        }
        long need = builder.pieces.stream().mapToLong(LinearCutSolver.Piece::lengthMm).sum();
        return new Group(
                builder.chita.getCategory() != null ? builder.chita.getCategory().getName() : builder.chita.getName(),
                List.copyOf(uses.values()),
                bars,
                plan.unplaced().stream().map(piece -> new Cut(piece.lengthMm(), piece.itemNo())).toList(),
                need,
                plan.stockMm(),
                remnant,
                waste,
                cost.setScale(2, RoundingMode.HALF_UP));
    }

    private List<Goods> stockGoods(Goods chita) {
        if (chita.getCategory() == null) {
            return hasLength(chita) && chita.getStatus() == Status.ACTIVE ? List.of(chita) : List.of();
        }
        Long categoryId = chita.getCategory().getId();
        return goodsRepository.findAll().stream()
                .filter(g -> g.getStatus() == Status.ACTIVE && hasLength(g))
                .filter(g -> g.getCategory() != null && Objects.equals(g.getCategory().getId(), categoryId))
                .toList();
    }

    /** Ombor birligi metr bo'lsa tannarx × uzunlik, aks holda bitta tayoq narxi. */
    private BigDecimal barCost(Goods goods, Long warehouseId) {
        BigDecimal unit = pricing.unitCost(goods, warehouseId);
        String unitName = goods.getUnitType() != null && goods.getUnitType().getName() != null
                ? goods.getUnitType().getName().trim().toLowerCase() : "";
        boolean perMeter = unitName.startsWith("m") || unitName.startsWith("м");
        return perMeter ? unit.multiply(goods.getLengthMm()).divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP) : unit;
    }

    private static boolean hasLength(Goods goods) {
        return goods.getLengthMm() != null && goods.getLengthMm().signum() > 0;
    }

    private static String groupKey(Goods chita) {
        return chita.getCategory() != null ? "c" + chita.getCategory().getId() : "g" + chita.getId();
    }

    public record Cut(int lengthMm, int itemNo) {
    }

    public record BarView(String name, int lengthMm, List<Cut> cuts, int restMm) {
    }

    public record StockUse(Long goodsId, String name, int lengthMm, int count, BigDecimal cost) {
    }

    /** Uzunliklar mm da, tannarx so'mda. remnantMm — omborga qaytadigan qoldiq, wasteMm — chiqindi. */
    public record Group(String name, List<StockUse> stocks, List<BarView> bars, List<Cut> unplaced,
                        long needMm, long stockMm, long remnantMm, long wasteMm, BigDecimal cost) {

        static final class Builder {
            private final Goods chita;
            private final List<LinearCutSolver.Piece> pieces = new ArrayList<>();

            Builder(Goods chita) {
                this.chita = chita;
            }
        }
    }
}
