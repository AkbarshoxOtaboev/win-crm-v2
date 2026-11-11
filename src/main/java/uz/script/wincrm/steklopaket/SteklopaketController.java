package uz.script.wincrm.steklopaket;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.utils.RestApiResponse;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/steklopaket")
@RequiredArgsConstructor
public class SteklopaketController {

    private final SteklopaketAdminService admin;
    private final SteklopaketPricingService pricing;
    private final SteklopaketMaterialService materials;
    private final ShatlankaService shatlanka;

    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('GOODS_VIEW','SALE_ORDER_CREATE','SALE_ORDER_EDIT','SALE_ORDER_VIEW')")
    public ResponseEntity<?> catalog() {
        return ResponseEntity.ok(RestApiResponse.builder().message("OK").data(catalogBody()).build());
    }

    @PostMapping("/formulas")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR')")
    public ResponseEntity<?> createFormula(@Valid @RequestBody FormulaRequest request) {
        return ResponseEntity.ok(RestApiResponse.builder()
                .message("Saqlandi")
                .data(formulaView(admin.saveFormula(null, request.getName(), inputs(request))))
                .build());
    }

    @PutMapping("/formulas/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR')")
    public ResponseEntity<?> updateFormula(@PathVariable Long id, @Valid @RequestBody FormulaRequest request) {
        return ResponseEntity.ok(RestApiResponse.builder()
                .message("Saqlandi")
                .data(formulaView(admin.saveFormula(id, request.getName(), inputs(request))))
                .build());
    }

    @DeleteMapping("/formulas/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR')")
    public ResponseEntity<?> deleteFormula(@PathVariable Long id) {
        admin.deleteFormula(id);
        return ResponseEntity.ok(RestApiResponse.builder().message("O‘chirildi").build());
    }

    @PostMapping("/formulas/{id}/active")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR')")
    public ResponseEntity<?> setActive(@PathVariable Long id, @RequestBody ActiveRequest request) {
        return ResponseEntity.ok(RestApiResponse.builder()
                .message("Saqlandi")
                .data(formulaView(admin.setActive(id, request.isActive())))
                .build());
    }

    @PutMapping("/tariffs")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR')")
    public ResponseEntity<?> saveTariffs(@RequestBody TariffSaveRequest request) {
        admin.saveTariffs(tariffInputs(request), chitaInputs(request),
                request.getGlassChargedSeparately(), request.getSealantGoodsId(), request.getDesiccantGoodsId(),
                new SteklopaketAdminService.ShatlankaInput(request.getCrossGoodsId(), request.getTeeGoodsId(),
                        request.getEndGoodsId(), request.getScrewGoodsId(), request.getScrewsPerEnd(),
                        request.getShatlankaDeductMm()));
        return ResponseEntity.ok(RestApiResponse.builder().message("Saqlandi").data(catalogBody()).build());
    }

    @PostMapping("/ensure")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('SALE_ORDER_CREATE','SALE_ORDER_EDIT')")
    public ResponseEntity<?> ensure(@Valid @RequestBody FormulaRequest request) {
        List<Long> ids = request.getLayers().stream().map(LayerRequest::getProductId).toList();
        List<SteklopaketLayerType> types = request.getLayers().stream().map(LayerRequest::getType).toList();
        SteklopaketFormula formula = pricing.ensureFormula(ids, types);
        return ResponseEntity.ok(RestApiResponse.builder().message("OK").data(formulaView(formula)).build());
    }

    @PostMapping("/quote")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('SALE_ORDER_CREATE','SALE_ORDER_EDIT')")
    public ResponseEntity<?> quote(@RequestBody QuoteRequest request) {
        SteklopaketSnapshot snapshot = pricing.quote(
                request.getFormulaId(), request.getClientId(), request.getWidth(), request.getHeight(),
                request.getCount(), request.getCurrency(), request.getExchangeRate(), request.getWarehouseId(),
                request.getMeterPrice(), request.getPriceNote());
        return ResponseEntity.ok(RestApiResponse.builder().message("OK").data(snapshot).build());
    }

    @PostMapping("/shatlanka/{itemId}/quote")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('SALE_ORDER_CREATE','SALE_ORDER_EDIT')")
    public ResponseEntity<?> shatlankaQuote(@PathVariable Long itemId, @RequestBody ShatlankaMath.Drawing drawing) {
        return ResponseEntity.ok(RestApiResponse.builder().message("OK").data(shatlanka.quote(itemId, drawing)).build());
    }

    @PutMapping("/shatlanka/{itemId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('SALE_ORDER_CREATE','SALE_ORDER_EDIT')")
    public ResponseEntity<?> shatlankaSave(@PathVariable Long itemId, @RequestBody ShatlankaMath.Drawing drawing) {
        return ResponseEntity.ok(RestApiResponse.builder().message("Saqlandi").data(shatlanka.save(itemId, drawing)).build());
    }

    @DeleteMapping("/shatlanka/{itemId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','DIRECTOR') or hasAnyAuthority('SALE_ORDER_CREATE','SALE_ORDER_EDIT')")
    public ResponseEntity<?> shatlankaRemove(@PathVariable Long itemId) {
        shatlanka.save(itemId, null);
        return ResponseEntity.ok(RestApiResponse.builder().message("O‘chirildi").build());
    }

    @GetMapping("/cost/{saleOrderId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    public ResponseEntity<?> cost(@PathVariable Long saleOrderId) {
        return ResponseEntity.ok(RestApiResponse.builder().message("OK").data(materials.costs(saleOrderId)).build());
    }

    private CatalogView catalogBody() {
        SteklopaketSetting setting = pricing.settings();
        CatalogView view = new CatalogView();
        view.formulas = admin.formulas().stream()
                .sorted(Comparator.comparing(SteklopaketFormula::getId))
                .map(this::formulaView)
                .toList();
        view.tariffs = admin.tariffs().stream().map(tariff -> {
            TariffView row = new TariffView();
            row.chitaId = tariff.getChita().getId();
            row.groupId = tariff.getClientGroup() != null ? tariff.getClientGroup().getId() : null;
            row.price = tariff.getPricePerMeter();
            row.currency = tariff.getCurrency();
            return row;
        }).toList();
        view.groups = admin.groups().stream().map(group -> {
            GroupView row = new GroupView();
            row.id = group.getId();
            row.name = group.getName();
            return row;
        }).toList();
        view.chitas = admin.chitas().stream().map(this::goodsView).toList();
        view.glasses = admin.glasses().stream().map(this::goodsView).toList();
        view.glassChargedSeparately = setting.isGlassChargedSeparately();
        view.sealantGoodsId = setting.getSealantGoods() != null ? setting.getSealantGoods().getId() : null;
        view.desiccantGoodsId = setting.getDesiccantGoods() != null ? setting.getDesiccantGoods().getId() : null;
        view.shatlankas = admin.shatlankas().stream().map(this::goodsView).toList();
        view.crossGoodsId = setting.getCrossGoods() != null ? setting.getCrossGoods().getId() : null;
        view.teeGoodsId = setting.getTeeGoods() != null ? setting.getTeeGoods().getId() : null;
        view.endGoodsId = setting.getEndGoods() != null ? setting.getEndGoods().getId() : null;
        view.screwGoodsId = setting.getScrewGoods() != null ? setting.getScrewGoods().getId() : null;
        view.screwsPerEnd = setting.screwsPerEndOrDefault();
        view.shatlankaDeductMm = setting.shatlankaDeductOrZero();
        view.canEditTariff = pricing.canSetPrice();
        return view;
    }

    private FormulaView formulaView(SteklopaketFormula formula) {
        FormulaView view = new FormulaView();
        view.id = formula.getId();
        view.name = formula.getName();
        view.active = formula.getStatus() == Status.ACTIVE;
        view.sellable = pricing.sellable(formula);
        view.layers = formula.getLayers() == null ? List.of() : formula.getLayers().stream()
                .sorted(Comparator.comparing(layer -> layer.getSortOrder() != null ? layer.getSortOrder() : 0))
                .map(layer -> {
                    LayerView row = new LayerView();
                    row.type = layer.getLayerType();
                    row.productId = layer.getProduct() != null ? layer.getProduct().getId() : null;
                    row.productName = layer.getProduct() != null ? layer.getProduct().getName() : null;
                    row.thickness = layer.getProduct() != null ? layer.getProduct().getThickness() : null;
                    return row;
                }).toList();
        return view;
    }

    private GoodsView goodsView(Goods goods) {
        GoodsView view = new GoodsView();
        view.id = goods.getId();
        view.name = goods.getName();
        view.thickness = goods.getThickness();
        view.priceSelling = goods.getPriceSelling();
        view.priceCurrency = goods.getPriceCurrency();
        view.wastePct = goods.getChitaWastePct();
        view.sealantGramsPerMeter = goods.getSealantGramsPerMeter();
        view.desiccantGramsPerMeter = goods.getDesiccantGramsPerMeter();
        view.unit = goods.getUnitType() != null ? goods.getUnitType().getName() : null;
        return view;
    }

    private List<SteklopaketAdminService.LayerInput> inputs(FormulaRequest request) {
        return request.getLayers().stream()
                .map(layer -> new SteklopaketAdminService.LayerInput(layer.getType(), layer.getProductId()))
                .toList();
    }

    private List<SteklopaketAdminService.TariffInput> tariffInputs(TariffSaveRequest request) {
        if (request.getTariffs() == null) {
            return List.of();
        }
        return request.getTariffs().stream()
                .map(row -> new SteklopaketAdminService.TariffInput(row.getChitaId(), row.getGroupId(), row.getPrice(), row.getCurrency()))
                .toList();
    }

    private List<SteklopaketAdminService.ChitaInput> chitaInputs(TariffSaveRequest request) {
        if (request.getChitas() == null) {
            return List.of();
        }
        return request.getChitas().stream()
                .map(row -> new SteklopaketAdminService.ChitaInput(row.getGoodsId(), row.getWastePct(),
                        row.getSealantGramsPerMeter(), row.getDesiccantGramsPerMeter()))
                .toList();
    }

    @Getter
    @Setter
    public static class FormulaRequest {
        private String name;
        @NotEmpty
        private List<LayerRequest> layers;
    }

    @Getter
    @Setter
    public static class LayerRequest {
        @NotNull
        private SteklopaketLayerType type;
        @NotNull
        private Long productId;
    }

    @Getter
    @Setter
    public static class ActiveRequest {
        private boolean active;
    }

    @Getter
    @Setter
    public static class TariffSaveRequest {
        private List<TariffRow> tariffs;
        private List<ChitaRow> chitas;
        private Boolean glassChargedSeparately;
        private Long sealantGoodsId;
        private Long desiccantGoodsId;
        private Long crossGoodsId;
        private Long teeGoodsId;
        private Long endGoodsId;
        private Long screwGoodsId;
        private Integer screwsPerEnd;
        private Integer shatlankaDeductMm;
    }

    @Getter
    @Setter
    public static class TariffRow {
        private Long chitaId;
        private Long groupId;
        private BigDecimal price;
        private Currency currency;
    }

    @Getter
    @Setter
    public static class ChitaRow {
        private Long goodsId;
        private BigDecimal wastePct;
        private BigDecimal sealantGramsPerMeter;
        private BigDecimal desiccantGramsPerMeter;
    }

    @Getter
    @Setter
    public static class QuoteRequest {
        private Long formulaId;
        private Long clientId;
        private Long warehouseId;
        private BigDecimal width;
        private BigDecimal height;
        private BigDecimal count;
        private Currency currency;
        private BigDecimal exchangeRate;
        private BigDecimal meterPrice;
        private String priceNote;
    }

    @Getter
    @Setter
    public static class CatalogView {
        private List<FormulaView> formulas;
        private List<TariffView> tariffs;
        private List<GroupView> groups;
        private List<GoodsView> chitas;
        private List<GoodsView> glasses;
        private boolean glassChargedSeparately;
        private Long sealantGoodsId;
        private Long desiccantGoodsId;
        private List<GoodsView> shatlankas;
        private Long crossGoodsId;
        private Long teeGoodsId;
        private Long endGoodsId;
        private Long screwGoodsId;
        private int screwsPerEnd;
        private int shatlankaDeductMm;
        private boolean canEditTariff;
    }

    @Getter
    @Setter
    public static class FormulaView {
        private Long id;
        private String name;
        private boolean active;
        private boolean sellable;
        private List<LayerView> layers;
    }

    @Getter
    @Setter
    public static class LayerView {
        private SteklopaketLayerType type;
        private Long productId;
        private String productName;
        private BigDecimal thickness;
    }

    @Getter
    @Setter
    public static class TariffView {
        private Long chitaId;
        private Long groupId;
        private BigDecimal price;
        private Currency currency;
    }

    @Getter
    @Setter
    public static class GroupView {
        private Long id;
        private String name;
    }

    @Getter
    @Setter
    public static class GoodsView {
        private Long id;
        private String name;
        private BigDecimal thickness;
        private BigDecimal priceSelling;
        private Currency priceCurrency;
        private BigDecimal wastePct;
        private BigDecimal sealantGramsPerMeter;
        private BigDecimal desiccantGramsPerMeter;
        private String unit;
    }
}
