package uz.script.wincrm.steklopaket;

import tools.jackson.databind.ObjectMapper;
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
    private final ObjectMapper objectMapper;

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
        List<BigDecimal> glassPrices = new ArrayList<>();
        Goods firstGlass = null;
        for (SteklopaketFormulaLayer layer : layers) {
            Goods product = layer.getProduct();
            if (layer.getLayerType() == SteklopaketLayerType.GLASS && firstGlass == null) {
                firstGlass = product;
            }
            BigDecimal tariff = null;
            BigDecimal waste = null;
            BigDecimal sealant = null;
            BigDecimal desiccant = null;
            BigDecimal kvmPrice = null;
            if (layer.getLayerType() == SteklopaketLayerType.CHITA) {
                SteklopaketTariff row = tariffFor(product.getId(), groupId);
                tariff = toOrder(row.getPricePerMeter(), row.getCurrency(), currency, rate);
                waste = product.getChitaWastePct() != null ? product.getChitaWastePct() : DEFAULT_WASTE;
                sealant = product.getSealantGramsPerMeter();
                desiccant = product.getDesiccantGramsPerMeter();
            } else if (chargeGlass) {
                kvmPrice = toOrder(product.getPriceSelling(), product.getPriceCurrency(), currency, rate);
                glassPrices.add(kvmPrice);
            }
            mathLayers.add(new SteklopaketMath.Layer(
                    layer.getLayerType(),
                    product.getThickness(),
                    kvmPrice,
                    tariff,
                    waste,
                    sealant,
                    desiccant,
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
        SteklopaketSetting setting = settings();
        BigDecimal cost = result.cost()
                .add(consumableCost(setting.getSealantGoods(), result.sealantKg(), warehouseId))
                .add(consumableCost(setting.getDesiccantGoods(), result.desiccantKg(), warehouseId))
                .setScale(2, RoundingMode.HALF_UP);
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
                .desiccantKg(result.desiccantKg())
                .priceNote(note)
                .layerNames(layers.stream().map(l -> l.getProduct().getName()).toList())
                .glassLayerPrices(glassPrices)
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
        entity.setGlassLayerPrices(SteklopaketMath.joinPrices(snapshot.getGlassLayerPrices()));
        entity.setAssemblyAmount(snapshot.getAssemblyAmount());
        entity.setGlassThicknessMm(snapshot.getGlassThicknessMm());
        entity.setGlassLayers(snapshot.getGlassLayers());
        entity.setPriceSelling(snapshot.getUnitPrice());
        entity.setPriceCost(snapshot.getUnitCost());
        entity.setPriceNote(snapshot.getPriceNote());
        entity.setCutCategory(null);
    }

    public record ShatlankaLine(String key, String name, String unit, BigDecimal auto, BigDecimal qty,
                                BigDecimal price, BigDecimal sum) {
    }

    /** Summalar buyurtma valyutasida. piecesMm — kesish uchun kesmalar. */
    public record ShatlankaCalc(BigDecimal meters, List<ShatlankaLine> lines, BigDecimal total, List<Integer> piecesMm) {
    }

    public boolean isShatlanka(Goods goods) {
        return goods != null && goods.getName() != null && goods.getName().toLowerCase().contains("shatlanka");
    }

    public ShatlankaMath.Drawing readShatlanka(String json) {
        ShatlankaMath.Drawing drawing;
        try {
            drawing = objectMapper.readValue(json, ShatlankaMath.Drawing.class);
        } catch (Exception e) {
            throw new BadRequestException("Shatlanka chizmasi o‘qilmadi");
        }
        return normalizeShatlanka(drawing);
    }

    public ShatlankaMath.Drawing normalizeShatlanka(ShatlankaMath.Drawing drawing) {
        try {
            return ShatlankaMath.normalize(drawing);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(e.getMessage());
        }
    }

    public String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BadRequestException("Shatlanka saqlanmadi");
        }
    }

    public ShatlankaMath.Result shatlankaGeometry(SaleOrderItem item, ShatlankaMath.Drawing drawing) {
        int inset = 2 * (item.getSealantDepthMm() != null ? item.getSealantDepthMm() : 0);
        int widthMm = item.getWidth().multiply(BigDecimal.TEN).intValue() - inset;
        int heightMm = item.getHeight().multiply(BigDecimal.TEN).intValue() - inset;
        return ShatlankaMath.calculate(drawing, widthMm, heightMm, settings().shatlankaDeductOrZero());
    }

    public ShatlankaCalc shatlankaCalc(SaleOrderItem item, ShatlankaMath.Drawing drawing) {
        SaleOrder order = item.getSaleOrder();
        Goods profile = goodsRepository.findById(drawing.profileId())
                .orElseThrow(() -> new ResourceNotFoundException("Shatlanka profili topilmadi"));
        if (!isShatlanka(profile)) {
            throw new BadRequestException("Profil sifatida faqat shatlanka mahsuloti tanlanadi");
        }
        Client client = order.getClient();
        Long groupId = client != null && client.getClientGroup() != null ? client.getClientGroup().getId() : null;
        Currency currency = order.currencyOrBase();
        BigDecimal rate = order.getExchangeRate();
        ShatlankaMath.Result geometry = shatlankaGeometry(item, drawing);
        SteklopaketTariff tariff = tariffFor(profile.getId(), groupId);
        BigDecimal meterPrice = toOrder(tariff.getPricePerMeter(), tariff.getCurrency(), currency, rate);
        List<ShatlankaLine> lines = new ArrayList<>();
        lines.add(new ShatlankaLine("PROFILE", profile.getName(), "m", geometry.meters(), geometry.meters(),
                meterPrice, geometry.meters().multiply(meterPrice).setScale(2, RoundingMode.HALF_UP)));
        SteklopaketSetting setting = settings();
        addPart(lines, "CROSS", setting.getCrossGoods(), geometry.cross(), drawing, currency, rate);
        addPart(lines, "TEE", setting.getTeeGoods(), geometry.tee(), drawing, currency, rate);
        addPart(lines, "END", setting.getEndGoods(), geometry.connectorEnds(), drawing, currency, rate);
        addPart(lines, "SCREW", setting.getScrewGoods(), geometry.screwEnds() * setting.screwsPerEndOrDefault(),
                drawing, currency, rate);
        BigDecimal total = lines.stream().map(ShatlankaLine::sum).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ShatlankaCalc(geometry.meters(), lines, total.setScale(2, RoundingMode.HALF_UP), geometry.piecesMm());
    }

    private void addPart(List<ShatlankaLine> lines, String key, Goods goods, int auto, ShatlankaMath.Drawing drawing,
                         Currency currency, BigDecimal rate) {
        BigDecimal manual = drawing.parts().get(key);
        BigDecimal qty = manual != null && manual.signum() >= 0 ? manual : BigDecimal.valueOf(auto);
        if (goods == null || (auto == 0 && qty.signum() == 0)) {
            return;
        }
        BigDecimal price = toOrder(goods.getPriceSelling(), goods.getPriceCurrency(), currency, rate);
        lines.add(new ShatlankaLine(key, goods.getName(), "dona", BigDecimal.valueOf(auto), qty, price,
                qty.multiply(price).setScale(2, RoundingMode.HALF_UP)));
    }

    /**
     * Saqlangan chizmadan shatlanka summasini qayta hisoblaydi (o'lcham, mijoz yoki tarif o'zgarganda).
     * Paket soni o'zgargan bo'lsa farq oxirgi variantga yoziladi.
     */
    public void applyShatlanka(SaleOrderItem item) {
        if (item.getShatlanka() == null) {
            item.setShatlankaCalc(null);
            item.setShatlankaMeters(null);
            item.setShatlankaAmount(null);
            syncUnitPrice(item);
            return;
        }
        ShatlankaMath.Drawing drawing = fitCount(readShatlanka(item.getShatlanka()), item.getCount());
        ShatlankaCalc calc = shatlankaCalc(item, drawing);
        item.setShatlanka(writeJson(drawing));
        item.setShatlankaCalc(writeJson(calc.lines()));
        item.setShatlankaMeters(calc.meters());
        item.setShatlankaAmount(calc.total());
        syncUnitPrice(item);
    }

    private ShatlankaMath.Drawing fitCount(ShatlankaMath.Drawing drawing, BigDecimal pieces) {
        int target = pieces != null ? pieces.setScale(0, RoundingMode.CEILING).intValue() : 0;
        int diff = target - ShatlankaMath.pieces(drawing);
        if (diff == 0) {
            return drawing;
        }
        List<ShatlankaMath.Variant> variants = new ArrayList<>(drawing.variants());
        ShatlankaMath.Variant last = variants.get(variants.size() - 1);
        if (last.count() + diff < 1) {
            throw new BadRequestException("Shatlanka variantlari soni paket soniga mos emas. Chizmani tuzating.");
        }
        variants.set(variants.size() - 1, new ShatlankaMath.Variant(last.count() + diff, last.ends(), last.lines()));
        return new ShatlankaMath.Drawing(drawing.profileId(), variants, drawing.parts());
    }

    /** Qator narxi = (oyna + yig'ish + shatlanka) / dona. */
    public static void syncUnitPrice(SaleOrderItem item) {
        BigDecimal pieces = item.getCount();
        if (pieces == null || pieces.signum() <= 0) {
            return;
        }
        BigDecimal total = nz(item.getGlassAmount()).add(nz(item.getAssemblyAmount())).add(nz(item.getShatlankaAmount()));
        item.setPriceSelling(total.divide(pieces, 4, RoundingMode.HALF_UP));
    }

    private static BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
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
            if (item.getShatlanka() != null) {
                applyShatlanka(item);
            }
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

    private BigDecimal consumableCost(Goods goods, BigDecimal kg, Long warehouseId) {
        if (goods == null || kg == null || kg.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return kg.multiply(unitCost(goods, warehouseId));
    }

    public BigDecimal unitCost(Goods goods, Long warehouseId) {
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
