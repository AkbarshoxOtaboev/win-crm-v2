package uz.script.wincrm.steklopaket;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import uz.script.wincrm.audit.AuditLog;
import uz.script.wincrm.audit.AuditLogService;
import uz.script.wincrm.clients.Client;
import uz.script.wincrm.clients.ClientGroup;
import uz.script.wincrm.clients.repository.ClientGroupRepository;
import uz.script.wincrm.clients.repository.ClientRepository;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.enums.Type;
import uz.script.wincrm.goods.repository.GoodsRepository;
import uz.script.wincrm.sale.SaleOrder;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.stock.service.StockService;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SteklopaketPricingService {

    private static final BigDecimal DEFAULT_WASTE = new BigDecimal("5");

    private final SteklopaketFormulaRepository formulaRepository;
    private final SteklopaketTariffRepository tariffRepository;
    private final SteklopaketSettingRepository settingRepository;
    private final GoodsRepository goodsRepository;
    private final ClientRepository clientRepository;
    private final ClientGroupRepository groupRepository;
    private final SaleOrderItemRepository itemRepository;
    private final StockService stockService;
    private final AuditLogService auditLogService;

    public SteklopaketSnapshot quote(Long formulaId, Long clientId, BigDecimal width, BigDecimal height,
                                     BigDecimal pieces, Currency orderCurrency, BigDecimal exchangeRate,
                                     Long warehouseId, BigDecimal meterOverride, String priceNote) {
        if (formulaId == null) {
            throw new BadRequestException("Formula tanlanmagan");
        }
        if (width == null || height == null || pieces == null
                || width.signum() <= 0 || height.signum() <= 0 || pieces.signum() <= 0) {
            throw new BadRequestException("Eni, bo‘yi va soni noldan katta bo‘lishi kerak");
        }
        SteklopaketFormula formula = formulaRepository.findById(formulaId)
                .orElseThrow(() -> new ResourceNotFoundException("Formula topilmadi"));
        if (formula.getStatus() != Status.ACTIVE) {
            throw new BadRequestException("Formula faol emas");
        }
        List<SteklopaketFormulaLayer> layers = sorted(formula);
        validateSequence(layers);
        if (!sellable(layers)) {
            throw new BadRequestException("Bu formula uchun standart tarif kiritilmagan");
        }
        Client client = clientId != null
                ? clientRepository.findById(clientId).orElseThrow(() -> new ResourceNotFoundException("Mijoz topilmadi"))
                : null;
        Long groupId = client != null && client.getClientGroup() != null ? client.getClientGroup().getId() : null;
        Currency currency = orderCurrency != null ? orderCurrency : Currency.UZS;
        BigDecimal rate = exchangeRate != null && exchangeRate.signum() > 0 ? exchangeRate : BigDecimal.ONE;
        boolean chargeGlass = settings().isGlassChargedSeparately();
        List<SteklopaketMath.Layer> mathLayers = new ArrayList<>();
        Goods firstGlass = null;
        for (SteklopaketFormulaLayer layer : layers) {
            Goods product = layer.getProduct();
            if (layer.getLayerType() == SteklopaketLayerType.GLASS && firstGlass == null) {
                firstGlass = product;
            }
            BigDecimal tariff = null;
            BigDecimal waste = null;
            BigDecimal sealant = null;
            BigDecimal kvmPrice = null;
            if (layer.getLayerType() == SteklopaketLayerType.CHITA) {
                SteklopaketTariff row = tariffFor(product.getId(), groupId);
                tariff = toOrder(row.getPricePerMeter(), row.getCurrency(), currency, rate);
                waste = product.getChitaWastePct() != null ? product.getChitaWastePct() : DEFAULT_WASTE;
                sealant = product.getSealantGramsPerMeter();
            } else if (chargeGlass) {
                kvmPrice = toOrder(product.getPriceSelling(), product.getPriceCurrency(), currency, rate);
            }
            mathLayers.add(new SteklopaketMath.Layer(
                    layer.getLayerType(),
                    product.getThickness(),
                    kvmPrice,
                    tariff,
                    waste,
                    sealant,
                    unitCost(product, warehouseId)
            ));
        }
        SteklopaketMath.Result result = SteklopaketMath.price(width, height, pieces, mathLayers, chargeGlass);
        BigDecimal meterPrice = result.meterPrice();
        BigDecimal assembly = result.assemblyAmount();
        BigDecimal total = result.total();
        String note = null;
        if (meterOverride != null && meterOverride.compareTo(meterPrice) != 0) {
            if (!canSetPrice()) {
                throw new BadRequestException("Metr narxini faqat rahbar o‘zgartira oladi");
            }
            if (priceNote == null || priceNote.isBlank()) {
                throw new BadRequestException("Narx o‘zgarishi uchun izoh majburiy");
            }
            note = priceNote.trim();
            auditPrice(formula.getName(), meterPrice, meterOverride, note);
            meterPrice = meterOverride;
            assembly = result.packageMeters().multiply(meterPrice).setScale(2, RoundingMode.HALF_UP);
            total = result.glassAmount().add(assembly);
        }
        BigDecimal cost = result.cost();
        Goods sealantGoods = settings().getSealantGoods();
        if (sealantGoods != null && result.sealantKg().signum() > 0) {
            cost = cost.add(result.sealantKg().multiply(unitCost(sealantGoods, warehouseId))).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal sellingUzs = currency.isBase() ? total : total.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        if (cost.signum() > 0 && sellingUzs.compareTo(cost) < 0 && !canSetPrice()) {
            throw new BadRequestException("Tannarxdan past sotuvni faqat rahbar saqlaydi");
        }
        BigDecimal unit = total.divide(pieces, 4, RoundingMode.HALF_UP);
        BigDecimal unitCost = pieces.signum() > 0
                ? cost.divide(pieces, 4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        return SteklopaketSnapshot.builder()
                .formulaId(formula.getId())
                .formulaName(formula.getName())
                .goodsId(firstGlass != null ? firstGlass.getId() : null)
                .goodsName(firstGlass != null ? firstGlass.getName() : formula.getName())
                .width(width)
                .height(height)
                .pieces(pieces)
                .areaTotal(result.areaTotal())
                .packageMeters(result.packageMeters())
                .meterPrice(meterPrice)
                .glassAmount(result.glassAmount())
                .assemblyAmount(assembly)
                .total(total)
                .unitPrice(unit)
                .unitCost(unitCost)
                .weightKg(result.weightKg())
                .glassThicknessMm(result.glassThicknessMm())
                .glassLayers(result.glassLayers())
                .chitaMeters(result.chitaMeters())
                .sealantKg(result.sealantKg())
                .priceNote(note)
                .layerNames(layers.stream().map(l -> l.getProduct().getName()).toList())
                .build();
    }

    public void copy(SaleOrderItem entity, SteklopaketSnapshot snapshot) {
        SteklopaketFormula formula = formulaRepository.findById(snapshot.getFormulaId())
                .orElseThrow(() -> new ResourceNotFoundException("Formula topilmadi"));
        Goods goods = goodsRepository.findById(snapshot.getGoodsId())
                .orElseThrow(() -> new ResourceNotFoundException("Mahsulot topilmadi"));
        entity.setFormula(formula);
        entity.setFormulaName(snapshot.getFormulaName());
        entity.setGoods(goods);
        entity.setWidth(snapshot.getWidth());
        entity.setHeight(snapshot.getHeight());
        entity.setCount(snapshot.getPieces());
        entity.setPackageMeters(snapshot.getPackageMeters());
        entity.setMeterPrice(snapshot.getMeterPrice());
        entity.setGlassAmount(snapshot.getGlassAmount());
        entity.setAssemblyAmount(snapshot.getAssemblyAmount());
        entity.setGlassThicknessMm(snapshot.getGlassThicknessMm());
        entity.setGlassLayers(snapshot.getGlassLayers());
        entity.setPriceSelling(snapshot.getUnitPrice());
        entity.setPriceCost(snapshot.getUnitCost());
        entity.setPriceNote(snapshot.getPriceNote());
        entity.setCutCategory(null);
    }

    public void repriceOrder(SaleOrder order) {
        if (order == null || order.getId() == null || order.getClient() == null) {
            return;
        }
        if (order.getSalesOrderStatus() != null && order.getSalesOrderStatus().isFinal()) {
            return;
        }
        Currency currency = order.currencyOrBase();
        BigDecimal rate = order.getExchangeRate();
        Long warehouseId = order.getWarehouse() != null ? order.getWarehouse().getId() : null;
        for (SaleOrderItem item : itemRepository.findAllBySaleOrderId(order.getId())) {
            if (item.getStatus() != Status.ACTIVE || item.getFormula() == null) {
                continue;
            }
            SteklopaketSnapshot snapshot = quote(
                    item.getFormula().getId(),
                    order.getClient().getId(),
                    item.getWidth(),
                    item.getHeight(),
                    item.getCount(),
                    currency,
                    rate,
                    warehouseId,
                    null,
                    null);
            copy(item, snapshot);
            item.setClient(order.getClient());
            itemRepository.save(item);
        }
    }

    public SteklopaketFormula ensureFormula(List<Long> productIds, List<SteklopaketLayerType> types) {
        List<SteklopaketFormula> formulas = formulaRepository.findAllWithLayers();
        for (SteklopaketFormula formula : formulas) {
            if (formula.getStatus() != Status.ACTIVE) {
                continue;
            }
            List<SteklopaketFormulaLayer> layers = sorted(formula);
            if (sameSequence(layers, productIds, types)) {
                return formula;
            }
        }
        List<Goods> products = new ArrayList<>();
        for (Long id : productIds) {
            products.add(goodsRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Mahsulot topilmadi: " + id)));
        }
        SteklopaketFormula formula = SteklopaketFormula.builder()
                .name(formulaName(products, types))
                .status(Status.ACTIVE)
                .layers(new ArrayList<>())
                .build();
        for (int i = 0; i < products.size(); i++) {
            SteklopaketFormulaLayer layer = SteklopaketFormulaLayer.builder()
                    .formula(formula)
                    .sortOrder(i + 1)
                    .layerType(types.get(i))
                    .product(products.get(i))
                    .status(Status.ACTIVE)
                    .build();
            formula.getLayers().add(layer);
        }
        validateSequence(formula.getLayers());
        return formulaRepository.save(formula);
    }

    public boolean sellable(SteklopaketFormula formula) {
        return formula.getStatus() == Status.ACTIVE && sellable(sorted(formula));
    }

    public boolean canSetPrice() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority authority : auth.getAuthorities()) {
            String name = authority.getAuthority();
            if ("ROLE_SUPER_ADMIN".equals(name) || "ROLE_DIRECTOR".equals(name)) {
                return true;
            }
        }
        return false;
    }

    public SteklopaketSetting settings() {
        return settingRepository.findAll().stream().findFirst().orElseGet(() ->
                settingRepository.save(SteklopaketSetting.builder()
                        .glassChargedSeparately(true)
                        .status(Status.ACTIVE)
                        .build()));
    }

    public void validateSequence(List<SteklopaketFormulaLayer> layers) {
        if (layers.size() < 3 || layers.size() % 2 == 0) {
            throw new BadRequestException("Formula oyna bilan boshlanib oyna bilan tugashi kerak");
        }
        for (int i = 0; i < layers.size(); i++) {
            SteklopaketLayerType expected = i % 2 == 0 ? SteklopaketLayerType.GLASS : SteklopaketLayerType.CHITA;
            SteklopaketFormulaLayer layer = layers.get(i);
            if (layer.getLayerType() != expected) {
                throw new BadRequestException("Oyna va chita navbatma-navbat bo‘lishi kerak");
            }
            Goods product = layer.getProduct();
            if (product == null) {
                throw new BadRequestException("Qatlamda mahsulot tanlanmagan");
            }
            if (expected == SteklopaketLayerType.GLASS && product.getType() != Type.WINDOW) {
                throw new BadRequestException("Oyna qatlamiga faqat oyna mahsuloti tanlanadi");
            }
            if (expected == SteklopaketLayerType.CHITA && !isChita(product)) {
                throw new BadRequestException("Chita qatlamiga faqat chita mahsuloti tanlanadi");
            }
        }
    }

    public boolean isChita(Goods goods) {
        return goods != null && goods.getName() != null && goods.getName().toLowerCase().contains("chita");
    }

    private boolean sellable(List<SteklopaketFormulaLayer> layers) {
        for (SteklopaketFormulaLayer layer : layers) {
            if (layer.getLayerType() != SteklopaketLayerType.CHITA) {
                continue;
            }
            SteklopaketTariff standard = tariffRepository.findByChita_IdAndClientGroupIsNull(layer.getProduct().getId())
                    .orElse(null);
            if (standard == null || standard.getPricePerMeter() == null || standard.getPricePerMeter().signum() <= 0) {
                return false;
            }
        }
        return true;
    }

    private SteklopaketTariff tariffFor(Long chitaId, Long groupId) {
        if (groupId != null) {
            SteklopaketTariff groupTariff = tariffRepository.findByChita_IdAndClientGroup_Id(chitaId, groupId).orElse(null);
            if (groupTariff != null && groupTariff.getPricePerMeter() != null && groupTariff.getPricePerMeter().signum() > 0) {
                return groupTariff;
            }
        }
        return tariffRepository.findByChita_IdAndClientGroupIsNull(chitaId)
                .orElseThrow(() -> new BadRequestException("Chita uchun standart tarif yo‘q"));
    }

    private BigDecimal unitCost(Goods goods, Long warehouseId) {
        if (warehouseId != null) {
            BigDecimal stock = stockService.getUnitCost(goods.getId(), warehouseId);
            if (stock != null && stock.signum() > 0) {
                return stock;
            }
        }
        return goods.getPriceCost() != null ? goods.getPriceCost() : BigDecimal.ZERO;
    }

    private BigDecimal toOrder(BigDecimal amount, Currency from, Currency orderCurrency, BigDecimal rate) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        Currency source = from != null ? from : Currency.UZS;
        if (source == orderCurrency) {
            return amount;
        }
        if (rate == null || rate.signum() <= 0) {
            throw new BadRequestException("Valyuta kursi kiritilmagan");
        }
        if (source.isBase()) {
            return amount.divide(rate, 4, RoundingMode.HALF_UP);
        }
        if (orderCurrency.isBase()) {
            return amount.multiply(rate).setScale(4, RoundingMode.HALF_UP);
        }
        throw new BadRequestException("Tarif valyutasi buyurtmaga mos emas");
    }

    private List<SteklopaketFormulaLayer> sorted(SteklopaketFormula formula) {
        if (formula.getLayers() == null) {
            return List.of();
        }
        return formula.getLayers().stream()
                .sorted(Comparator.comparing(layer -> layer.getSortOrder() != null ? layer.getSortOrder() : 0))
                .toList();
    }

    private boolean sameSequence(List<SteklopaketFormulaLayer> layers, List<Long> productIds, List<SteklopaketLayerType> types) {
        if (layers.size() != productIds.size()) {
            return false;
        }
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i).getLayerType() != types.get(i)) {
                return false;
            }
            if (!Objects.equals(layers.get(i).getProduct().getId(), productIds.get(i))) {
                return false;
            }
        }
        return true;
    }

    public String formulaName(List<Goods> products, List<SteklopaketLayerType> types) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            Goods goods = products.get(i);
            if (types.get(i) == SteklopaketLayerType.GLASS && goods.getThickness() != null) {
                parts.add(goods.getThickness().stripTrailingZeros().toPlainString());
            } else {
                parts.add(lastNumber(goods.getName()));
            }
        }
        return String.join("-", parts);
    }

    private String lastNumber(String name) {
        String digits = "";
        String current = "";
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isDigit(c)) {
                current += c;
            } else if (!current.isEmpty()) {
                digits = current;
                current = "";
            }
        }
        if (!current.isEmpty()) {
            digits = current;
        }
        return digits.isEmpty() ? name : digits;
    }

    private void auditPrice(String formula, BigDecimal from, BigDecimal to, String note) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "Anonymous";
        auditLogService.save(AuditLog.builder()
                .username(username)
                .entity("SteklopaketTariff")
                .action("UPDATE")
                .description("Formula " + formula + " metr narxi " + from.stripTrailingZeros().toPlainString()
                        + " → " + to.stripTrailingZeros().toPlainString() + ". Sabab: " + note)
                .createdAt(LocalDateTime.now())
                .build());
    }

    public ClientGroup group(Long id) {
        if (id == null) {
            return null;
        }
        return groupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mijoz guruhi topilmadi"));
    }
}
