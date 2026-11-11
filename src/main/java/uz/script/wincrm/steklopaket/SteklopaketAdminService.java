package uz.script.wincrm.steklopaket;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import uz.script.wincrm.audit.AuditLog;
import uz.script.wincrm.audit.AuditLogService;
import uz.script.wincrm.clients.ClientGroup;
import uz.script.wincrm.clients.repository.ClientGroupRepository;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.enums.Type;
import uz.script.wincrm.goods.repository.GoodsRepository;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SteklopaketAdminService {

    private final SteklopaketFormulaRepository formulaRepository;
    private final SteklopaketTariffRepository tariffRepository;
    private final GoodsRepository goodsRepository;
    private final ClientGroupRepository groupRepository;
    private final SteklopaketPricingService pricing;
    private final AuditLogService auditLogService;

    public List<SteklopaketFormula> formulas() {
        return formulaRepository.findAllWithLayers();
    }

    public SteklopaketFormula saveFormula(Long id, String name, List<LayerInput> layers) {
        if (layers == null || layers.isEmpty()) {
            throw new BadRequestException("Kamida uch qatlam kerak");
        }
        SteklopaketFormula formula = id != null
                ? formulaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Formula topilmadi"))
                : SteklopaketFormula.builder().status(Status.ACTIVE).layers(new ArrayList<>()).build();
        if (formula.getLayers() == null) {
            formula.setLayers(new ArrayList<>());
        }
        formula.getLayers().clear();
        List<Goods> products = new ArrayList<>();
        List<SteklopaketLayerType> types = new ArrayList<>();
        int order = 1;
        for (LayerInput input : layers) {
            Goods product = goodsRepository.findById(input.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Mahsulot topilmadi"));
            SteklopaketFormulaLayer layer = SteklopaketFormulaLayer.builder()
                    .formula(formula)
                    .sortOrder(order++)
                    .layerType(input.type())
                    .product(product)
                    .status(Status.ACTIVE)
                    .build();
            formula.getLayers().add(layer);
            products.add(product);
            types.add(input.type());
        }
        pricing.validateSequence(formula.getLayers());
        formula.setName(name != null && !name.isBlank() ? name.trim() : pricing.formulaName(products, types));
        formula.setStatus(Status.ACTIVE);
        return formulaRepository.save(formula);
    }

    public SteklopaketFormula setActive(Long id, boolean active) {
        SteklopaketFormula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Formula topilmadi"));
        formula.setStatus(active ? Status.ACTIVE : Status.DISABLED);
        return formulaRepository.save(formula);
    }

    public void deleteFormula(Long id) {
        SteklopaketFormula formula = formulaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Formula topilmadi"));
        formula.setStatus(Status.DELETED);
        formulaRepository.save(formula);
    }

    public List<SteklopaketTariff> saveTariffs(List<TariffInput> rows, List<ChitaInput> chitas,
                                               Boolean chargeGlass, Long sealantGoodsId, Long desiccantGoodsId,
                                               ShatlankaInput shatlanka) {
        if (rows != null) {
            for (TariffInput row : rows) {
                if (row.price() == null || row.price().signum() < 0) {
                    throw new BadRequestException("Tarif manfiy bo‘lishi mumkin emas");
                }
                Goods chita = goodsRepository.findById(row.chitaId())
                        .orElseThrow(() -> new ResourceNotFoundException("Chita topilmadi"));
                if (!pricing.isChita(chita) && !pricing.isShatlanka(chita)) {
                    throw new BadRequestException("Tarif faqat chita yoki shatlanka mahsulotiga yoziladi");
                }
                ClientGroup group = row.groupId() != null ? pricing.group(row.groupId()) : null;
                SteklopaketTariff tariff = group == null
                        ? tariffRepository.findByChita_IdAndClientGroupIsNull(chita.getId()).orElse(null)
                        : tariffRepository.findByChita_IdAndClientGroup_Id(chita.getId(), group.getId()).orElse(null);
                BigDecimal previous = tariff != null ? tariff.getPricePerMeter() : null;
                if (tariff == null) {
                    tariff = SteklopaketTariff.builder()
                            .chita(chita)
                            .clientGroup(group)
                            .status(Status.ACTIVE)
                            .build();
                }
                tariff.setPricePerMeter(row.price());
                tariff.setCurrency(row.currency() != null ? row.currency() : Currency.UZS);
                tariffRepository.save(tariff);
                if (previous == null || previous.compareTo(row.price()) != 0) {
                    audit(chita.getName(), group != null ? group.getName() : "Oddiy", previous, row.price());
                }
            }
        }
        if (chitas != null) {
            for (ChitaInput input : chitas) {
                Goods goods = goodsRepository.findById(input.goodsId())
                        .orElseThrow(() -> new ResourceNotFoundException("Chita topilmadi"));
                goods.setChitaWastePct(input.wastePct());
                goods.setSealantGramsPerMeter(input.sealantGramsPerMeter());
                goods.setDesiccantGramsPerMeter(input.desiccantGramsPerMeter());
                goodsRepository.save(goods);
            }
        }
        SteklopaketSetting setting = pricing.settings();
        if (chargeGlass != null) {
            setting.setGlassChargedSeparately(chargeGlass);
        }
        if (sealantGoodsId != null) {
            if (sealantGoodsId <= 0) {
                setting.setSealantGoods(null);
            } else {
                setting.setSealantGoods(goodsRepository.findById(sealantGoodsId)
                        .orElseThrow(() -> new ResourceNotFoundException("Germetik mahsuloti topilmadi")));
            }
        }
        if (desiccantGoodsId != null) {
            setting.setDesiccantGoods(desiccantGoodsId <= 0 ? null : goodsRepository.findById(desiccantGoodsId)
                    .orElseThrow(() -> new ResourceNotFoundException("Dori mahsuloti topilmadi")));
        }
        if (shatlanka != null) {
            if (shatlanka.crossGoodsId() != null) {
                setting.setCrossGoods(part(shatlanka.crossGoodsId()));
            }
            if (shatlanka.teeGoodsId() != null) {
                setting.setTeeGoods(part(shatlanka.teeGoodsId()));
            }
            if (shatlanka.endGoodsId() != null) {
                setting.setEndGoods(part(shatlanka.endGoodsId()));
            }
            if (shatlanka.screwGoodsId() != null) {
                setting.setScrewGoods(part(shatlanka.screwGoodsId()));
            }
            if (shatlanka.screwsPerEnd() != null) {
                setting.setScrewsPerEnd(Math.max(1, shatlanka.screwsPerEnd()));
            }
            if (shatlanka.deductMm() != null) {
                setting.setShatlankaDeductMm(Math.max(0, shatlanka.deductMm()));
            }
        }
        return tariffRepository.findAllFetched();
    }

    public List<SteklopaketTariff> tariffs() {
        return tariffRepository.findAllFetched();
    }

    public List<Goods> chitas() {
        return goodsRepository.findAll().stream()
                .filter(pricing::isChita)
                .filter(g -> g.getStatus() == Status.ACTIVE)
                .sorted(Comparator.comparing(Goods::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Goods> shatlankas() {
        return goodsRepository.findAll().stream()
                .filter(pricing::isShatlanka)
                .filter(g -> g.getStatus() == Status.ACTIVE)
                .sorted(Comparator.comparing(Goods::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Goods part(Long goodsId) {
        return goodsId <= 0 ? null : goodsRepository.findById(goodsId)
                .orElseThrow(() -> new ResourceNotFoundException("Ulagich mahsuloti topilmadi"));
    }

    public List<Goods> glasses() {
        return goodsRepository.findAll().stream()
                .filter(g -> g.getType() == Type.WINDOW && g.getStatus() == Status.ACTIVE)
                .sorted(Comparator.comparing(Goods::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<ClientGroup> groups() {
        return groupRepository.findAll().stream()
                .filter(g -> g.getStatus() == Status.ACTIVE)
                .sorted(Comparator.comparing(ClientGroup::getId))
                .toList();
    }

    private void audit(String chita, String group, BigDecimal from, BigDecimal to) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        auditLogService.save(AuditLog.builder()
                .username(auth != null ? auth.getName() : "Anonymous")
                .entity("SteklopaketTariff")
                .action(from == null ? "CREATE" : "UPDATE")
                .description(chita + " / " + group + ": "
                        + (from == null ? "—" : from.stripTrailingZeros().toPlainString())
                        + " → " + to.stripTrailingZeros().toPlainString())
                .createdAt(LocalDateTime.now())
                .build());
    }

    public record LayerInput(SteklopaketLayerType type, Long productId) {
    }

    public record TariffInput(Long chitaId, Long groupId, BigDecimal price, Currency currency) {
    }

    /** null — o'zgarmaydi, 0 — tozalanadi. */
    public record ShatlankaInput(Long crossGoodsId, Long teeGoodsId, Long endGoodsId, Long screwGoodsId,
                                 Integer screwsPerEnd, Integer deductMm) {
    }

    public record ChitaInput(Long goodsId, BigDecimal wastePct, BigDecimal sealantGramsPerMeter,
                             BigDecimal desiccantGramsPerMeter) {
    }
}
