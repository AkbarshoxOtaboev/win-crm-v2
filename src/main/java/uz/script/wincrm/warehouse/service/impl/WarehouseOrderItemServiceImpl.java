package uz.script.wincrm.warehouse.service.impl;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import uz.script.wincrm.audit.AuditAction;
import uz.script.wincrm.audit.Auditable;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.currency.CurrencyMath;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.expense.repository.ImportExpenseAllocationRepository;
import uz.script.wincrm.goods.Goods;
import uz.script.wincrm.goods.enums.Type;
import uz.script.wincrm.goods.repository.GoodsRepository;
import uz.script.wincrm.stock.service.StockService;
import uz.script.wincrm.suppliers.Supplier;
import uz.script.wincrm.suppliers.repository.SupplierRepository;
import uz.script.wincrm.suppliers.service.SupplierBalanceService;
import uz.script.wincrm.utils.Status;
import uz.script.wincrm.warehouse.Warehouse;
import uz.script.wincrm.warehouse.WarehouseOrder;
import uz.script.wincrm.warehouse.WarehouseOrderItem;
import uz.script.wincrm.warehouse.dto.WarehouseOrderItemDTO;
import uz.script.wincrm.warehouse.enums.WarehouseOrderStatus;
import uz.script.wincrm.warehouse.mapper.WarehouseOrderItemMapper;
import uz.script.wincrm.warehouse.repository.WarehouseOrderItemRepository;
import uz.script.wincrm.warehouse.repository.WarehouseOrderRepository;
import uz.script.wincrm.warehouse.repository.WarehouseRepository;
import uz.script.wincrm.warehouse.response.WarehouseOrderItemResponse;
import uz.script.wincrm.warehouse.service.WarehouseOrderItemService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class WarehouseOrderItemServiceImpl implements WarehouseOrderItemService {

    private final WarehouseOrderItemRepository repository;
    private final WarehouseRepository warehouseRepository;
    private final WarehouseOrderRepository warehouseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final GoodsRepository goodsRepository;
    private final WarehouseOrderItemMapper mapper;
    private final StockService stockService;
    private final SupplierBalanceService supplierBalanceService;
    private final ImportExpenseAllocationRepository importAllocationRepository;

    @Override
    @Auditable(
            action = AuditAction.CREATE,
            entity = "WarehouseOrderItem"
    )
//    @Caching(evict = {
//            @CacheEvict(value = "warehouseOrderItems", allEntries = true),
//            @CacheEvict(value = {"warehouseOrders", "warehouseOrder"}, allEntries = true)
//    })
    @Transactional
    public WarehouseOrderItemResponse create(WarehouseOrderItemDTO dto) {
        log.info("Create warehouse order item");

        Warehouse warehouse = findWarehouse(dto.getWarehouseId());
        WarehouseOrder warehouseOrder = findWarehouseOrder(dto.getWarehouseOrderId());
        Supplier supplier = findSupplier(dto.getSupplierId());
        Goods goods = findGoods(dto.getGoodsId());

        applyWindowQuantities(goods, dto);

        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        WarehouseOrderItem item = mapper.toEntity(dto, warehouse, warehouseOrder, supplier, goods);
        item.setCreatedUsername(username);
        item.setSortOrder(nextSortOrder(warehouseOrder.getId(), dto.getInsertAfterItemId()));

        item = repository.save(item);
        applyLatestPrices(goods, warehouseOrder, dto);
        // Order hali NEW bo'lsa — item Stock'ga qo'shilmaydi.
        // Barcha item'lar birdan WarehouseOrderServiceImpl#transferToWarehouse chaqirilganda Stock'ga tushadi.
        // Order allaqachon TRANSFERRED bo'lsa (tuzatish/qo'shimcha kirim) — yangi item darhol Stock'ga qo'shiladi,
        // chunki shu orderning boshqa item'lari allaqachon Stock'da.
        if (warehouseOrder.getOrderStatus() == WarehouseOrderStatus.TRANSFERRED) {
            stockService.increaseStock(
                    dto.getGoodsId(),
                    dto.getWarehouseId(),
                    dto.getCount(),
                    dto.getPieceCount(),
                    warehouseOrder.arrivalUnitBase(dto.getPriceCost(), dto.getCashPrice()),
                    warehouseOrder.getId(),
                    null);
        }
        recalculateOrderTotalSum(warehouseOrder);

        return mapper.toResponse(item);
    }

    @Override
//    @Cacheable(value = "warehouseOrderItem", key = "#id")
    public WarehouseOrderItemResponse findById(Long id) {
        log.info("Fetch warehouse order item by id {}", id);

        WarehouseOrderItem item = repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Warehouse order item not found with id: " + id));

        return withImportExpenses(List.of(mapper.toResponse(item)), List.of(item)).get(0);
    }

    @Override
//    @Cacheable(value = "warehouseOrderItems")
    public List<WarehouseOrderItemResponse> fetchAllItems() {
        log.info("Fetch all warehouse order items");

        return repository.findAll()
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
//    @Cacheable(value = "warehouseOrderItemsByOrder", key = "#warehouseOrderId")
    public List<WarehouseOrderItemResponse> fetchByWarehouseOrderId(Long warehouseOrderId) {
        log.info("Fetch warehouse order items by order id {}", warehouseOrderId);

        List<WarehouseOrderItem> items = repository.findOrderedByWarehouseOrderId(warehouseOrderId);
        List<WarehouseOrderItemResponse> responses = items.stream().map(mapper::toResponse).toList();
        return withImportExpenses(responses, items);
    }

    /**
     * Taqsimlangan import xarajatlar (so'm ekvivalent). Sotish narxiga ta'sir qilmaydi.
     */
    private List<WarehouseOrderItemResponse> withImportExpenses(
            List<WarehouseOrderItemResponse> responses,
            List<WarehouseOrderItem> items
    ) {
        if (responses.isEmpty()) {
            return responses;
        }
        List<Long> itemIds = items.stream().map(WarehouseOrderItem::getId).toList();
        Map<Long, BigDecimal> byItem = new HashMap<>();
        for (Object[] row : importAllocationRepository.sumByItemAndCurrency(itemIds)) {
            Long itemId = (Long) row[0];
            Currency currency = CurrencyMath.orBase((Currency) row[1]);
            BigDecimal amount = row[2] instanceof BigDecimal d ? d : new BigDecimal(row[2].toString());
            WarehouseOrderItem item = items.stream().filter(i -> i.getId().equals(itemId)).findFirst().orElse(null);
            WarehouseOrder order = item != null ? item.getWarehouseOrder() : null;
            BigDecimal som = toSom(amount, currency, order);
            byItem.merge(itemId, som, BigDecimal::add);
        }
        for (WarehouseOrderItemResponse response : responses) {
            response.setImportExpenseAmount(byItem.getOrDefault(response.getId(), BigDecimal.ZERO));
        }
        return responses;
    }

    private static BigDecimal toSom(BigDecimal amount, Currency currency, WarehouseOrder order) {
        if (amount == null || amount.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        if (currency == null || currency.isBase()) {
            return amount;
        }
        BigDecimal rate = order != null ? order.getExchangeRate() : null;
        if (rate != null && rate.signum() > 0) {
            return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        }
        return amount;
    }

    @Override
    public List<WarehouseOrderItemResponse> fetchByGoodsId(Long goodsId) {
        log.info("Fetch warehouse order items by goods id {}", goodsId);

        return repository.findAllByGoodsId(goodsId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    @Auditable(
            action = AuditAction.UPDATE,
            entity = "WarehouseOrderItem"
    )
//    @Caching(evict = {
//            @CacheEvict(value = {"warehouseOrderItems", "warehouseOrderItem", "warehouseOrderItemsByOrder"}, allEntries = true),
//            @CacheEvict(value = {"warehouseOrders", "warehouseOrder"}, allEntries = true)
//    })
    @Transactional
    public WarehouseOrderItemResponse update(Long id, WarehouseOrderItemDTO dto) {
        log.info("Update warehouse order item with id {}", id);

        WarehouseOrderItem item = repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Warehouse order item not found with id: " + id));

        Warehouse warehouse = findWarehouse(dto.getWarehouseId());
        WarehouseOrder warehouseOrder = findWarehouseOrder(dto.getWarehouseOrderId());
        Supplier supplier = findSupplier(dto.getSupplierId());
        Goods goods = findGoods(dto.getGoodsId());

        applyWindowQuantities(goods, dto);

        WarehouseOrder previousOrder = item.getWarehouseOrder();
        if (previousOrder.getCurrency() != warehouseOrder.getCurrency()) {
            throw new BadRequestException("Pozitsiyani boshqa valyutadagi hujjatga ko'chirib bo'lmaydi");
        }

        boolean wasInStock = previousOrder.getOrderStatus() == WarehouseOrderStatus.TRANSFERRED;
        boolean willBeInStock = warehouseOrder.getOrderStatus() == WarehouseOrderStatus.TRANSFERRED;

        Long previousGoodsId = item.getGoods().getId();
        Long previousWarehouseId = item.getWarehouse().getId();
        BigDecimal previousCount = item.getCount();
        BigDecimal previousPieceCount = item.getPieceCount() != null ? item.getPieceCount() : previousCount;

        mapper.updateEntity(item, dto, warehouse, warehouseOrder, supplier, goods);
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        item.setCreatedUsername(username);
        item = repository.save(item);
        applyLatestPrices(goods, warehouseOrder, dto);

        // Faqat item avval haqiqatan Stockda hisobga olingan bo'lsa (order TRANSFERRED edi) - eskisini ayiramiz
        if (wasInStock) {
            Long prevOrderId = previousOrder != null ? previousOrder.getId() : warehouseOrder.getId();
            stockService.decreaseStock(
                    previousGoodsId, previousWarehouseId, previousCount, previousPieceCount, prevOrderId, null);
        }
       // Faqat item endi tegishli bo'ladigan order TRANSFERRED bo'lsa - yangisini qo'shamiz
        if (willBeInStock) {
            stockService.increaseStock(
                    dto.getGoodsId(),
                    dto.getWarehouseId(),
                    dto.getCount(),
                    dto.getPieceCount(),
                    warehouseOrder.arrivalUnitBase(dto.getPriceCost(), dto.getCashPrice()),
                    warehouseOrder.getId(),
                    null);
        }

        recalculateOrderTotalSum(warehouseOrder);
        if (previousOrder != null && !previousOrder.getId().equals(warehouseOrder.getId())) {
            recalculateOrderTotalSum(previousOrder);
        }

        return mapper.toResponse(item);
    }

    @Override
    @Auditable(
            action = AuditAction.DELETE,
            entity = "WarehouseOrderItem"
    )
//    @Caching(evict = {
//            @CacheEvict(value = {"warehouseOrderItems", "warehouseOrderItem", "warehouseOrderItemsByOrder"}, allEntries = true),
//            @CacheEvict(value = {"warehouseOrders", "warehouseOrder"}, allEntries = true)
//    })
    public void delete(Long id) {
        log.info("Delete warehouse order item with id {}", id);

        WarehouseOrderItem item = repository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Warehouse order item not found with id: " + id));

        item.setStatus(Status.DELETED);
        repository.save(item);

        if (item.getWarehouseOrder().getOrderStatus() == WarehouseOrderStatus.TRANSFERRED) {
            BigDecimal pieces = item.getPieceCount() != null ? item.getPieceCount() : item.getCount();
            stockService.decreaseStock(
                    item.getGoods().getId(),
                    item.getWarehouse().getId(),
                    item.getCount(),
                    pieces,
                    item.getWarehouseOrder().getId(),
                    null);
        }

        recalculateOrderTotalSum(item.getWarehouseOrder());
    }

    /**
     * Yangi qator tartib raqami. Nusxa manba qatorning yoniga qo‘yiladi,
     * oddiy qo‘shish oxiriga. Mavjud qatorlarning o‘rni saqlanadi.
     */
    private int nextSortOrder(Long orderId, Long insertAfterItemId) {
        List<WarehouseOrderItem> items = repository.findOrderedByWarehouseOrderId(orderId);
        int seq = 1;
        for (WarehouseOrderItem existing : items) {
            if (existing.getSortOrder() == null || existing.getSortOrder() != seq) {
                existing.setSortOrder(seq);
            }
            seq++;
        }
        if (insertAfterItemId == null) {
            repository.saveAll(items);
            return seq;
        }
        int sourceIndex = -1;
        for (int i = 0; i < items.size(); i++) {
            if (insertAfterItemId.equals(items.get(i).getId())) {
                sourceIndex = i;
                break;
            }
        }
        if (sourceIndex < 0) {
            repository.saveAll(items);
            return seq;
        }
        for (int i = sourceIndex + 1; i < items.size(); i++) {
            items.get(i).setSortOrder(i + 2);
        }
        repository.saveAll(items);
        return sourceIndex + 2;
    }

    /**
     * Mahsulot kartochkasida narx kiritilmaydi: oxirgi kirimdagi kelgan narx (so'mda) va
     * sotish narxi (kirim valyutasida) mahsulotning joriy narxi bo'ladi.
     */
    private void applyLatestPrices(Goods goods, WarehouseOrder order, WarehouseOrderItemDTO dto) {
        BigDecimal cost = order.toBase(dto.getPriceCost());
        if (cost != null && cost.signum() > 0) {
            goods.setPriceCost(cost);
        }
        if (dto.getPriceSelling() != null && dto.getPriceSelling().signum() > 0) {
            goods.setPriceSelling(dto.getPriceSelling());
            goods.setPriceCurrency(order.getCurrency() != null ? order.getCurrency() : Currency.BASE);
        }
        goodsRepository.save(goods);
    }

    /**
     * WINDOW: pieceCount = dona (foydalanuvchi kiritgan), count = kv.m.
     * Boshqa turlar: pieceCount = count.
     */
    private void applyWindowQuantities(Goods goods, WarehouseOrderItemDTO dto) {
        BigDecimal pieces = dto.getCount();
        BigDecimal stockQty = resolveWindowCount(goods, dto.getWeight(), dto.getHeight(), pieces);
        dto.setPieceCount(pieces);
        dto.setCount(stockQty);
    }

    /**
     * WarehouseOrder.totalSum ni faol item'lar asosida qayta hisoblaydi va
     * eski/yangi totalSum orasidagi farqni supplier balansiga (totalPurchase/totalDebt)
     * qo'llaydi. Item qo'shilishi, o'chirilishi yoki tahrirlanishi natijasida
     * totalSum o'zgargan barcha holatlar shu yerdan o'tadi.
     */
    private void recalculateOrderTotalSum(WarehouseOrder warehouseOrder) {
        List<WarehouseOrderItem> items = repository.findAllByWarehouseOrderId(warehouseOrder.getId());

        BigDecimal itemsTotal = items.stream()
                .filter(i -> i.getStatus() == Status.ACTIVE)
                .map(i -> i.getPriceCost().multiply(i.getCount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal serviceFee = warehouseOrder.getServiceFee() != null
                ? warehouseOrder.getServiceFee()
                : BigDecimal.ZERO;
        BigDecimal newTotal = itemsTotal.add(serviceFee);

        BigDecimal oldTotal = warehouseOrder.getTotalSum() != null
                ? warehouseOrder.getTotalSum()
                : BigDecimal.ZERO;

        warehouseOrder.setTotalSum(newTotal);
        warehouseOrderRepository.save(warehouseOrder);

        BigDecimal diff = newTotal.subtract(oldTotal);
        Long supplierId = warehouseOrder.getSupplier().getId();
        // Summa + naqd (cashPrice) birgalikda balansda ko'rinsin.
        supplierBalanceService.recalculate(supplierId);
        if (diff.compareTo(BigDecimal.ZERO) != 0) {
            log.info("Supplier balance recalculated after order total change. SupplierId: {}, Diff: {} {}",
                    supplierId, diff, warehouseOrder.getCurrency());
        }
    }

    /**
     * WINDOW: count (kv.m) = (eni_sm * boyi_sm * dona) / 10000.
     * Eni/bo‘yi santimetrda keladi (weight/height).
     * Boshqa turlar uchun dtoCount o'zgarishsiz qaytariladi.
     */
    private BigDecimal resolveWindowCount(
            Goods goods,
            BigDecimal widthCm,
            BigDecimal heightCm,
            BigDecimal dtoCount
    ) {
        if (goods.getType() != Type.WINDOW) {
            return dtoCount;
        }
        if (widthCm == null || heightCm == null) {
            throw new BadRequestException("Oyna (WINDOW) uchun eni va bo‘yi majburiy!");
        }
        if (widthCm.compareTo(BigDecimal.ZERO) <= 0 || heightCm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Eni va bo‘yi noldan katta bo‘lishi kerak!");
        }
        if (dtoCount == null || dtoCount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Soni noldan katta bo‘lishi kerak!");
        }
        BigDecimal kvm = widthCm
                .multiply(heightCm)
                .multiply(dtoCount)
                .divide(BigDecimal.valueOf(10_000), uz.script.wincrm.stock.StockPieces.SCALE, RoundingMode.HALF_UP);
        log.info("WINDOW kv.m: ({}sm * {}sm * {}) / 10000 = {}", widthCm, heightCm, dtoCount, kvm);
        return kvm;
    }

    private Warehouse findWarehouse(Long id) {
        return warehouseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with id: " + id));
    }

    private WarehouseOrder findWarehouseOrder(Long id) {
        return warehouseOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse order not found with id: " + id));
    }

    private Supplier findSupplier(Long id) {
        return supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + id));
    }

    private Goods findGoods(Long id) {
        return goodsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Goods not found with id: " + id));
    }
}