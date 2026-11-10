package uz.script.wincrm.workshop.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.production.ProductionAssignment;
import uz.script.wincrm.production.ProductionOrder;
import uz.script.wincrm.production.enums.ProductionAssignmentStatus;
import uz.script.wincrm.production.enums.ProductionOrderStatus;
import uz.script.wincrm.production.repository.ProductionAssignmentRepository;
import uz.script.wincrm.sale.SaleOrder;
import uz.script.wincrm.sale.repository.SaleOrderItemRepository;
import uz.script.wincrm.sale.service.SaleOrderBaseConverter;
import uz.script.wincrm.utils.Status;
import uz.script.wincrm.workshop.Workshop;
import uz.script.wincrm.workshop.WorkshopBalance;
import uz.script.wincrm.workshop.WorkshopBalanceEntry;
import uz.script.wincrm.workshop.WorkshopPayCalculator;
import uz.script.wincrm.workshop.enums.WorkshopPayBasis;
import uz.script.wincrm.workshop.enums.WorkshopBalanceEventType;
import uz.script.wincrm.workshop.repository.WorkshopBalanceEntryRepository;
import uz.script.wincrm.workshop.repository.WorkshopBalanceRepository;
import uz.script.wincrm.workshop.repository.WorkshopRepository;
import uz.script.wincrm.workshop.response.WorkshopDashboardResponse;
import uz.script.wincrm.workshop.service.WorkshopBalanceService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class WorkshopBalanceServiceImpl implements WorkshopBalanceService {

    private final WorkshopRepository workshopRepository;
    private final WorkshopBalanceRepository balanceRepository;
    private final WorkshopBalanceEntryRepository entryRepository;
    private final ProductionAssignmentRepository assignmentRepository;
    private final SaleOrderItemRepository saleOrderItemRepository;
    private final SaleOrderBaseConverter baseConverter;

    @Override
    @Transactional
    public void creditForAssignment(ProductionAssignment assignment, WorkshopBalanceEventType eventType) {
        if (assignment == null || assignment.getId() == null) {
            return;
        }
        if (entryRepository.existsByAssignment_IdAndEventType(assignment.getId(), eventType)) {
            return;
        }

        Workshop workshop = assignment.getWorkshop();
        ProductionOrder order = assignment.getProductionOrder();
        SaleOrder saleOrder = order != null ? order.getSaleOrder() : null;
        if (workshop == null || saleOrder == null) {
            return;
        }

        PayQuote quote = quote(workshop, assignment, saleOrder);
        if (quote.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        if (quote.basis() == WorkshopPayBasis.PERCENT && assignment.getFeePercent() == null) {
            assignment.setFeePercent(quote.feePercent());
            assignmentRepository.save(assignment);
        }
        SaleOrderBaseConverter.Conversion fx = quote.fx();
        BigDecimal feePercent = quote.feePercent();
        BigDecimal orderTotal = quote.orderTotal();
        BigDecimal amount = quote.amount();

        WorkshopBalance balance = getOrCreateBalance(workshop.getId());
        balance.setTotalEarned(nullSafe(balance.getTotalEarned()).add(amount));
        balance.setBalance(nullSafe(balance.getBalance()).add(amount));
        balance.setLastUpdated(LocalDateTime.now());
        balanceRepository.save(balance);

        WorkshopBalanceEntry entry = WorkshopBalanceEntry.builder()
                .workshop(workshop)
                .assignment(assignment)
                .productionOrder(order)
                .saleOrder(saleOrder)
                .eventType(eventType)
                .orderTotalSum(orderTotal)
                .sourceCurrency(fx.currency())
                .sourceAmount(fx.sourceAmount())
                .exchangeRate(fx.rate())
                .feePercent(feePercent)
                .payBasis(quote.basis())
                .measureQty(quote.measureQty())
                .pieceRate(quote.pieceRate())
                .amount(amount)
                .occurredAt(LocalDateTime.now())
                .status(Status.ACTIVE)
                .build();
        entryRepository.save(entry);

        log.info("Workshop {} credited {} for {} (assignment={})",
                workshop.getId(), amount, eventType, assignment.getId());
    }

    @Override
    @Transactional
    public void setAssignmentFeePercent(Long assignmentId, BigDecimal feePercent) {
        if (feePercent == null || feePercent.compareTo(BigDecimal.ZERO) < 0
                || feePercent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BadRequestException("Foiz 0 dan 100 gacha bo‘lishi kerak");
        }

        ProductionAssignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Assignment not found with id: " + assignmentId));

        if (assignment.getAssignmentStatus() != ProductionAssignmentStatus.DONE) {
            throw new BadRequestException("Faqat bajarilgan ish uchun foiz belgilash mumkin");
        }
        WorkshopPayBasis basis = assignment.getWorkshop() != null && assignment.getWorkshop().getPayBasis() != null
                ? assignment.getWorkshop().getPayBasis()
                : WorkshopPayBasis.PERCENT;
        if (basis != WorkshopPayBasis.PERCENT) {
            throw new BadRequestException("Bu sex foiz bilan emas, o‘lchov stavkasi bilan hisoblanadi");
        }

        assignment.setFeePercent(feePercent);
        assignmentRepository.save(assignment);

        // Recreate/adjust FINISH credit with new percent
        adjustOrCreateCredit(assignment, WorkshopBalanceEventType.FINISH);
        // If ACCEPT already exists, adjust it too so both events use the same designated %
        if (entryRepository.existsByAssignment_IdAndEventType(
                assignment.getId(), WorkshopBalanceEventType.ACCEPT)) {
            adjustOrCreateCredit(assignment, WorkshopBalanceEventType.ACCEPT);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public WorkshopDashboardResponse dashboard(Long workshopId, LocalDate fromDate, LocalDate toDate) {
        Workshop workshop = workshopRepository.findById(workshopId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Workshop not found with id: " + workshopId));
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("Boshlanish sanasi tugash sanasidan keyin bo'lishi mumkin emas");
        }

        List<ProductionAssignment> open = assignmentRepository
                .findByWorkshop_IdAndAssignmentStatusInOrderByCreatedAtAsc(
                        workshopId,
                        List.of(ProductionAssignmentStatus.PENDING, ProductionAssignmentStatus.ACTIVE))
                .stream()
                .filter(a -> a.getProductionOrder() == null
                        || a.getProductionOrder().getProductionStatus() != ProductionOrderStatus.CANCELLED)
                .toList();

        List<ProductionAssignment> done = assignmentRepository.findDoneBetween(workshopId, fromDate, toDate);

        long queuedCount = 0;
        BigDecimal queuedSum = BigDecimal.ZERO;
        long inProgressCount = 0;
        BigDecimal inProgressSum = BigDecimal.ZERO;

        for (ProductionAssignment a : open) {
            BigDecimal sum = orderSum(a);
            if (a.getAssignmentStatus() == ProductionAssignmentStatus.PENDING) {
                queuedCount++;
                queuedSum = queuedSum.add(sum);
            } else if (a.getAssignmentStatus() == ProductionAssignmentStatus.ACTIVE) {
                inProgressCount++;
                inProgressSum = inProgressSum.add(sum);
            }
        }

        BigDecimal doneSum = BigDecimal.ZERO;
        List<WorkshopDashboardResponse.CompletedWorkItem> completed = new ArrayList<>();
        for (ProductionAssignment a : done) {
            BigDecimal sum = orderSum(a);
            doneSum = doneSum.add(sum);
            SaleOrder sale = a.getProductionOrder() != null ? a.getProductionOrder().getSaleOrder() : null;
            PayQuote quote = sale != null ? quote(workshop, a, sale) : PayQuote.empty();
            completed.add(WorkshopDashboardResponse.CompletedWorkItem.builder()
                    .assignmentId(a.getId())
                    .productionOrderId(a.getProductionOrder() != null ? a.getProductionOrder().getId() : null)
                    .saleOrderId(sale != null ? sale.getId() : null)
                    .clientFullName(sale != null && sale.getClient() != null
                            ? sale.getClient().getFullName()
                            : null)
                    .orderTotalSum(sum)
                    .feePercent(quote.feePercent())
                    .payBasis(quote.basis())
                    .measureQty(quote.measureQty())
                    .pieceRate(quote.pieceRate())
                    .earnedAmount(quote.amount())
                    .acceptedAt(a.getStartedAt())
                    .submittedAt(a.getFinishedAt())
                    .sequenceNo(a.getSequenceNo())
                    .build());
        }

        WorkshopBalance balance = balanceRepository.findByWorkshop_Id(workshopId).orElse(null);

        return WorkshopDashboardResponse.builder()
                .workshopId(workshop.getId())
                .workshopName(workshop.getName())
                .feePercent(workshop.getFeePercent() != null ? workshop.getFeePercent() : BigDecimal.ZERO)
                .payBasis(basisOf(workshop))
                .pieceRate(workshop.getPieceRate())
                .balance(balance != null ? nullSafe(balance.getBalance()) : BigDecimal.ZERO)
                .totalEarned(balance != null ? nullSafe(balance.getTotalEarned()) : BigDecimal.ZERO)
                .queuedCount(queuedCount)
                .queuedSum(queuedSum)
                .inProgressCount(inProgressCount)
                .inProgressSum(inProgressSum)
                .doneCount(done.size())
                .doneSum(doneSum)
                .completedWorks(completed)
                .build();
    }

    private void adjustOrCreateCredit(ProductionAssignment assignment, WorkshopBalanceEventType eventType) {
        Workshop workshop = assignment.getWorkshop();
        ProductionOrder order = assignment.getProductionOrder();
        SaleOrder saleOrder = order.getSaleOrder();
        PayQuote quote = quote(workshop, assignment, saleOrder);
        BigDecimal feePercent = quote.feePercent();
        SaleOrderBaseConverter.Conversion fx = quote.fx();
        BigDecimal orderTotal = quote.orderTotal();
        BigDecimal newAmount = quote.amount();

        var existingOpt = entryRepository.findByAssignment_IdAndEventType(assignment.getId(), eventType);
        WorkshopBalance balance = getOrCreateBalance(workshop.getId());

        if (existingOpt.isPresent()) {
            WorkshopBalanceEntry entry = existingOpt.get();
            BigDecimal oldAmount = nullSafe(entry.getAmount());
            BigDecimal delta = newAmount.subtract(oldAmount);
            balance.setTotalEarned(nullSafe(balance.getTotalEarned()).add(delta));
            balance.setBalance(nullSafe(balance.getBalance()).add(delta));
            balance.setLastUpdated(LocalDateTime.now());
            balanceRepository.save(balance);

            entry.setFeePercent(feePercent);
            entry.setPayBasis(quote.basis());
            entry.setMeasureQty(quote.measureQty());
            entry.setPieceRate(quote.pieceRate());
            entry.setOrderTotalSum(orderTotal);
            entry.setSourceCurrency(fx.currency());
            entry.setSourceAmount(fx.sourceAmount());
            entry.setExchangeRate(fx.rate());
            entry.setAmount(newAmount);
            entryRepository.save(entry);
            return;
        }

        if (newAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        balance.setTotalEarned(nullSafe(balance.getTotalEarned()).add(newAmount));
        balance.setBalance(nullSafe(balance.getBalance()).add(newAmount));
        balance.setLastUpdated(LocalDateTime.now());
        balanceRepository.save(balance);

        entryRepository.save(WorkshopBalanceEntry.builder()
                .workshop(workshop)
                .assignment(assignment)
                .productionOrder(order)
                .saleOrder(saleOrder)
                .eventType(eventType)
                .orderTotalSum(orderTotal)
                .sourceCurrency(fx.currency())
                .sourceAmount(fx.sourceAmount())
                .exchangeRate(fx.rate())
                .feePercent(feePercent)
                .payBasis(quote.basis())
                .measureQty(quote.measureQty())
                .pieceRate(quote.pieceRate())
                .amount(newAmount)
                .occurredAt(LocalDateTime.now())
                .status(Status.ACTIVE)
                .build());
    }

    private WorkshopBalance getOrCreateBalance(Long workshopId) {
        return balanceRepository.findByWorkshopIdForUpdate(workshopId)
                .orElseGet(() -> {
                    Workshop workshop = workshopRepository.findById(workshopId)
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "Workshop not found with id: " + workshopId));
                    WorkshopBalance created = WorkshopBalance.builder()
                            .workshop(workshop)
                            .totalEarned(BigDecimal.ZERO)
                            .totalPaid(BigDecimal.ZERO)
                            .balance(BigDecimal.ZERO)
                            .lastUpdated(LocalDateTime.now())
                            .status(Status.ACTIVE)
                            .build();
                    return balanceRepository.save(created);
                });
    }

    private BigDecimal resolveFeePercent(ProductionAssignment assignment, Workshop workshop) {
        if (assignment.getFeePercent() != null) {
            return assignment.getFeePercent();
        }
        if (workshop.getFeePercent() != null) {
            return workshop.getFeePercent();
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal orderSum(ProductionAssignment a) {
        if (a.getProductionOrder() == null || a.getProductionOrder().getSaleOrder() == null) {
            return BigDecimal.ZERO;
        }
        SaleOrder sale = a.getProductionOrder().getSaleOrder();
        return sale.toBase(sale.totalSumWithoutDelivery());
    }

    private BigDecimal nullSafe(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private WorkshopPayBasis basisOf(Workshop workshop) {
        return workshop.getPayBasis() != null ? workshop.getPayBasis() : WorkshopPayBasis.PERCENT;
    }

    private PayQuote quote(Workshop workshop, ProductionAssignment assignment, SaleOrder saleOrder) {
        WorkshopPayBasis basis = basisOf(workshop);
        SaleOrderBaseConverter.Conversion fx = baseConverter.convertToday(
                saleOrder, saleOrder.totalSumWithoutDelivery());
        BigDecimal orderTotal = fx.baseAmount();
        if (basis == WorkshopPayBasis.PERCENT) {
            BigDecimal fee = resolveFeePercent(assignment, workshop);
            BigDecimal amount = orderTotal.multiply(fee)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            return new PayQuote(basis, orderTotal, fee, null, null, amount, fx);
        }
        BigDecimal rate = workshop.getPieceRate() != null ? workshop.getPieceRate() : BigDecimal.ZERO;
        BigDecimal measure = WorkshopPayCalculator.measure(
                saleOrderItemRepository.findAllBySaleOrderId(saleOrder.getId()), basis, workshop.getName());
        BigDecimal amount = measure.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return new PayQuote(basis, orderTotal, BigDecimal.ZERO, measure, rate, amount, fx);
    }

    private record PayQuote(
            WorkshopPayBasis basis,
            BigDecimal orderTotal,
            BigDecimal feePercent,
            BigDecimal measureQty,
            BigDecimal pieceRate,
            BigDecimal amount,
            SaleOrderBaseConverter.Conversion fx
    ) {
        static PayQuote empty() {
            return new PayQuote(WorkshopPayBasis.PERCENT, BigDecimal.ZERO, BigDecimal.ZERO,
                    null, null, BigDecimal.ZERO, null);
        }
    }
}
