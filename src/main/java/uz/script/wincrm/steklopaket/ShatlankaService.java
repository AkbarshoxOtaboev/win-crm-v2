package uz.script.wincrm.steklopaket;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.clients.service.ClientBalanceService;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.sale.SaleOrder;
import uz.script.wincrm.sale.SaleOrderItem;
import uz.script.wincrm.sale.enums.SalesOrderStatus;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.sale.repository.SaleOrderRepository;

import java.math.BigDecimal;

/** Paket qatoriga shatlanka chizmasini saqlash. Summa qator narxiga va buyurtma jamiga qo'shiladi. */
@Service
@RequiredArgsConstructor
public class ShatlankaService {

    private final SaleOrderItemRepository itemRepository;
    private final SaleOrderRepository orderRepository;
    private final SteklopaketPricingService pricing;
    private final ClientBalanceService clientBalanceService;

    @Transactional(readOnly = true)
    public SteklopaketPricingService.ShatlankaCalc quote(Long itemId, ShatlankaMath.Drawing drawing) {
        SaleOrderItem item = packageItem(itemId);
        ShatlankaMath.Drawing normalized = pricing.normalizeShatlanka(drawing);
        checkCount(item, normalized);
        return pricing.shatlankaCalc(item, normalized);
    }

    /** drawing null bo'lsa shatlanka olib tashlanadi. */
    @Transactional
    public SteklopaketPricingService.ShatlankaCalc save(Long itemId, ShatlankaMath.Drawing drawing) {
        SaleOrderItem item = packageItem(itemId);
        SaleOrder order = item.getSaleOrder();
        if (order.getSalesOrderStatus() != null && order.getSalesOrderStatus().isFinal()) {
            throw new BadRequestException("Yakunlangan buyurtmada shatlanka o‘zgartirilmaydi");
        }
        BigDecimal before = nz(item.getShatlankaAmount());
        SteklopaketPricingService.ShatlankaCalc calc = null;
        if (drawing == null) {
            item.setShatlanka(null);
        } else {
            ShatlankaMath.Drawing normalized = pricing.normalizeShatlanka(drawing);
            checkCount(item, normalized);
            item.setShatlanka(pricing.writeJson(normalized));
        }
        pricing.applyShatlanka(item);
        if (item.getShatlanka() != null) {
            calc = pricing.shatlankaCalc(item, pricing.readShatlanka(item.getShatlanka()));
        }
        itemRepository.save(item);
        BigDecimal delta = nz(item.getShatlankaAmount()).subtract(before);
        if (delta.signum() != 0 && order.getOriginalTotalSum() != null) {
            order.setOriginalTotalSum(order.getOriginalTotalSum().add(delta));
            BigDecimal discount = nz(order.getDiscountAmount());
            BigDecimal total = order.getOriginalTotalSum().subtract(discount).add(order.deliveryFeeOrZero());
            order.setTotalSum(total);
            order.setDebtSum(order.getSalesOrderStatus() == SalesOrderStatus.CANCELLED
                    ? BigDecimal.ZERO
                    : total.subtract(nz(order.getPaidSum())));
            orderRepository.save(order);
            if (order.getClient() != null) {
                clientBalanceService.recalculateClientBalance(order.getClient().getId());
            }
        }
        return calc;
    }

    private SaleOrderItem packageItem(Long itemId) {
        SaleOrderItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Qator topilmadi"));
        if (item.getFormula() == null || item.getWidth() == null || item.getHeight() == null) {
            throw new BadRequestException("Shatlanka faqat steklopaket qatoriga qo‘yiladi");
        }
        return item;
    }

    private static void checkCount(SaleOrderItem item, ShatlankaMath.Drawing drawing) {
        int pieces = item.getCount() != null ? item.getCount().intValue() : 0;
        if (ShatlankaMath.pieces(drawing) != pieces) {
            throw new BadRequestException("Variantlar soni jami " + pieces + " dona bo‘lishi kerak");
        }
    }

    private static BigDecimal nz(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
