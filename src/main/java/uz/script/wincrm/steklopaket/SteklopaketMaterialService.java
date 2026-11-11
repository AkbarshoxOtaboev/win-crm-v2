package uz.script.wincrm.steklopaket;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.repository.GoodsRepository;
import uz.script.wincrm.production.ProductionOrder;
import uz.script.wincrm.sale.SaleOrder;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.stock.service.StockService;
import uz.script.wincrm.utils.Status;
import uz.script.wincrm.workshop.Workshop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SteklopaketMaterialService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final BigDecimal DEFAULT_WASTE = new BigDecimal("5");

    private final SaleOrderItemRepository itemRepository;
    private final SteklopaketFormulaRepository formulaRepository;
    private final StockService stockService;
    private final SteklopaketPricingService pricing;
    private final GoodsRepository goodsRepository;

    public void issueOnStart(ProductionOrder order, Workshop workshop) {
        if (order == null || workshop == null || !paketWorkshop(workshop.getName())) {
            return;
        }
        if (Boolean.TRUE.equals(order.getMaterialsIssued())) {
            return;
        }
        SaleOrder sale = order.getSaleOrder();
        if (sale == null || sale.getWarehouse() == null) {
            return;
        }
        Long warehouseId = sale.getWarehouse().getId();
        Map<Long, BigDecimal> need = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        Goods sealant = pricing.settings().getSealantGoods();
        Goods desiccant = pricing.settings().getDesiccantGoods();
        for (SaleOrderItem item : itemRepository.findAllBySaleOrderId(sale.getId())) {
            if (item.getStatus() != Status.ACTIVE || item.getFormula() == null || item.getPackageMeters() == null) {
                continue;
            }
            SteklopaketFormula formula = formulaRepository.findById(item.getFormula().getId()).orElse(null);
            if (formula == null || formula.getLayers() == null) {
                continue;
            }
            for (SteklopaketFormulaLayer layer : formula.getLayers()) {
                if (layer.getLayerType() != SteklopaketLayerType.CHITA || layer.getProduct() == null) {
                    continue;
                }
                Goods chita = layer.getProduct();
                BigDecimal waste = chita.getChitaWastePct() != null ? chita.getChitaWastePct() : DEFAULT_WASTE;
                BigDecimal meters = item.getPackageMeters().multiply(
                        BigDecimal.ONE.add(waste.divide(HUNDRED, 6, RoundingMode.HALF_UP)));
                add(need, names, chita, meters);
                if (sealant != null && chita.getSealantGramsPerMeter() != null) {
                    BigDecimal kg = item.getPackageMeters().multiply(chita.getSealantGramsPerMeter())
                            .divide(THOUSAND, 4, RoundingMode.HALF_UP);
                    add(need, names, sealant, kg);
                }
                if (desiccant != null && chita.getDesiccantGramsPerMeter() != null) {
                    BigDecimal kg = item.getPackageMeters().multiply(chita.getDesiccantGramsPerMeter())
                            .divide(THOUSAND, 4, RoundingMode.HALF_UP);
                    add(need, names, desiccant, kg);
                }
            }
        }
        if (need.isEmpty()) {
            return;
        }
        for (Map.Entry<Long, BigDecimal> entry : need.entrySet()) {
            BigDecimal available = stockService.getAvailableStock(entry.getKey(), warehouseId);
            BigDecimal have = available != null ? available : BigDecimal.ZERO;
            if (have.compareTo(entry.getValue()) < 0) {
                throw new BadRequestException(names.get(entry.getKey()) + " yetarli emas. Kerak "
                        + entry.getValue().stripTrailingZeros().toPlainString()
                        + ", omborda " + have.stripTrailingZeros().toPlainString());
            }
        }
        for (Map.Entry<Long, BigDecimal> entry : need.entrySet()) {
            stockService.decreaseStock(entry.getKey(), warehouseId, entry.getValue(), entry.getValue());
        }
        order.setMaterialsIssued(true);
    }

    @Transactional(readOnly = true)
    public List<ItemCost> costs(Long saleOrderId) {
        Goods sealant = pricing.settings().getSealantGoods();
        Goods desiccant = pricing.settings().getDesiccantGoods();
        List<ItemCost> result = new ArrayList<>();
        for (SaleOrderItem item : itemRepository.findAllBySaleOrderId(saleOrderId)) {
            if (item.getStatus() != Status.ACTIVE || item.getFormula() == null || item.getPackageMeters() == null) {
                continue;
            }
            SteklopaketFormula formula = formulaRepository.findById(item.getFormula().getId()).orElse(null);
            if (formula == null || formula.getLayers() == null) {
                continue;
            }
            SaleOrder sale = item.getSaleOrder();
            Long warehouseId = sale.getWarehouse() != null ? sale.getWarehouse().getId() : null;
            BigDecimal meters = item.getPackageMeters();
            BigDecimal area = item.getWidth().multiply(item.getHeight()).multiply(item.getCount())
                    .divide(BigDecimal.valueOf(10_000), 4, RoundingMode.HALF_UP);
            List<CostLine> lines = new ArrayList<>();
            BigDecimal sealantKg = BigDecimal.ZERO;
            BigDecimal desiccantKg = BigDecimal.ZERO;
            for (SteklopaketFormulaLayer layer : formula.getLayers().stream()
                    .sorted(Comparator.comparing(l -> l.getSortOrder() != null ? l.getSortOrder() : 0)).toList()) {
                Goods product = layer.getProduct();
                if (product == null) {
                    continue;
                }
                if (layer.getLayerType() == SteklopaketLayerType.GLASS) {
                    lines.add(line(product, "kv", area, warehouseId));
                    continue;
                }
                BigDecimal waste = product.getChitaWastePct() != null ? product.getChitaWastePct() : DEFAULT_WASTE;
                lines.add(line(product, "m", meters.multiply(BigDecimal.ONE.add(waste.divide(HUNDRED, 6, RoundingMode.HALF_UP))), warehouseId));
                sealantKg = sealantKg.add(perMeter(meters, product.getSealantGramsPerMeter()));
                desiccantKg = desiccantKg.add(perMeter(meters, product.getDesiccantGramsPerMeter()));
            }
            if (sealant != null && sealantKg.signum() > 0) {
                lines.add(line(sealant, "kg", sealantKg, warehouseId));
            }
            if (desiccant != null && desiccantKg.signum() > 0) {
                lines.add(line(desiccant, "kg", desiccantKg, warehouseId));
            }
            if (item.getShatlanka() != null) {
                ShatlankaMath.Drawing drawing = pricing.readShatlanka(item.getShatlanka());
                for (SteklopaketPricingService.ShatlankaLine part : pricing.shatlankaCalc(item, drawing).lines()) {
                    Goods goods = "PROFILE".equals(part.key())
                            ? goodsRepository.findById(drawing.profileId()).orElse(null)
                            : partGoods(part.key());
                    if (goods != null && part.qty().signum() > 0) {
                        lines.add("PROFILE".equals(part.key())
                                ? meterLine(goods, part.qty(), warehouseId)
                                : line(goods, "dona", part.qty(), warehouseId));
                    }
                }
            }
            BigDecimal total = lines.stream().map(CostLine::sum).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal selling = nz(item.getGlassAmount()).add(nz(item.getAssemblyAmount())).add(nz(item.getShatlankaAmount()));
            if (!sale.currencyOrBase().isBase() && sale.getExchangeRate() != null) {
                selling = selling.multiply(sale.getExchangeRate());
            }
            result.add(new ItemCost(item.getId(), lines, total, selling.setScale(2, RoundingMode.HALF_UP)));
        }
        return result;
    }

    private CostLine line(Goods goods, String unit, BigDecimal qty, Long warehouseId) {
        BigDecimal price = pricing.unitCost(goods, warehouseId);
        BigDecimal q = qty.setScale(4, RoundingMode.HALF_UP);
        return new CostLine(goods.getName(), unit, q, price, q.multiply(price).setScale(2, RoundingMode.HALF_UP));
    }

    /** Profil tayoq (dona) bilan hisoblansa, 1 metr tannarxi = tayoq tannarxi / uzunligi. */
    private CostLine meterLine(Goods goods, BigDecimal meters, Long warehouseId) {
        BigDecimal price = pricing.unitCost(goods, warehouseId);
        String unit = goods.getUnitType() != null && goods.getUnitType().getName() != null
                ? goods.getUnitType().getName().trim().toLowerCase() : "";
        boolean perMeter = unit.startsWith("m") || unit.startsWith("м");
        if (!perMeter && goods.getLengthMm() != null && goods.getLengthMm().signum() > 0) {
            price = price.multiply(THOUSAND).divide(goods.getLengthMm(), 2, RoundingMode.HALF_UP);
        }
        BigDecimal q = meters.setScale(4, RoundingMode.HALF_UP);
        return new CostLine(goods.getName(), "m", q, price, q.multiply(price).setScale(2, RoundingMode.HALF_UP));
    }

    private Goods partGoods(String key) {
        SteklopaketSetting setting = pricing.settings();
        return switch (key) {
            case "CROSS" -> setting.getCrossGoods();
            case "TEE" -> setting.getTeeGoods();
            case "END" -> setting.getEndGoods();
            case "SCREW" -> setting.getScrewGoods();
            default -> null;
        };
    }

    private static BigDecimal perMeter(BigDecimal meters, BigDecimal grams) {
        if (grams == null || grams.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return meters.multiply(grams).divide(THOUSAND, 6, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    public record CostLine(String name, String unit, BigDecimal qty, BigDecimal unitCost, BigDecimal sum) {
    }

    /** Summalar asosiy valyutada (so'm). */
    public record ItemCost(Long itemId, List<CostLine> lines, BigDecimal total, BigDecimal selling) {
    }

    public static boolean paketWorkshop(String name) {
        if (name == null) {
            return false;
        }
        String n = name.toLowerCase();
        return n.contains("paket") || n.contains("steklo");
    }

    public static boolean cuttingWorkshop(String name) {
        return name != null && name.toLowerCase().contains("kes");
    }

    private void add(Map<Long, BigDecimal> need, Map<Long, String> names, Goods goods, BigDecimal qty) {
        if (qty == null || qty.signum() <= 0) {
            return;
        }
        need.merge(goods.getId(), qty, BigDecimal::add);
        names.putIfAbsent(goods.getId(), goods.getName());
    }
}
