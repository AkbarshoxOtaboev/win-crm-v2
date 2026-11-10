package uz.script.wincrm.steklopaket;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.production.ProductionOrder;
import uz.script.wincrm.sale.SaleOrder;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.stock.service.StockService;
import uz.script.wincrm.utils.Status;
import uz.script.wincrm.workshop.Workshop;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
