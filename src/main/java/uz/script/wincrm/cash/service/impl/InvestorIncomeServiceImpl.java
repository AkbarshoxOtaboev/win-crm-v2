package uz.script.wincrm.cash.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.audit.AuditAction;
import uz.script.wincrm.audit.Auditable;
import uz.script.wincrm.cash.CashSource;
import uz.script.wincrm.cash.InvestorIncome;
import uz.script.wincrm.cash.dto.InvestorIncomeDTO;
import uz.script.wincrm.cash.repository.InvestorCashReleaseRepository;
import uz.script.wincrm.cash.repository.InvestorIncomeRepository;
import uz.script.wincrm.cash.response.InvestorIncomeResponse;
import uz.script.wincrm.cash.service.InvestorIncomeService;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.currency.CurrencyMath;
import uz.script.wincrm.currency.service.ExchangeRateService;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.payment.PaymentType;
import uz.script.wincrm.payment.repository.PaymentTypeRepository;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class InvestorIncomeServiceImpl implements InvestorIncomeService {

    private final InvestorIncomeRepository repository;
    private final InvestorCashReleaseRepository releaseRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final ExchangeRateService exchangeRateService;

    @Override
    @Auditable(action = AuditAction.CREATE, entity = "InvestorIncome")
    public InvestorIncomeResponse create(InvestorIncomeDTO dto) {
        String name = dto.getInvestorName() != null ? dto.getInvestorName().trim() : "";
        if (name.isEmpty()) {
            throw new BadRequestException("Investor nomi shart");
        }
        PaymentType type = paymentTypeRepository.findById(dto.getPaymentTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment type not found: " + dto.getPaymentTypeId()));
        Currency currency = CurrencyMath.orBase(type.getCurrency());
        InvestorIncome entity = InvestorIncome.builder()
                .investorName(name)
                .incomeDate(dto.getIncomeDate())
                .amount(dto.getAmount())
                .paymentType(type)
                .currency(currency)
                .exchangeRate(currency.isBase() ? null : rateOrNull(currency, dto.getIncomeDate()))
                .note(blankToNull(dto.getNote()))
                .cashSource(CashSource.INVESTOR)
                .status(Status.ACTIVE)
                .build();
        return toResponse(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestorIncomeResponse> search(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BadRequestException("Sana oralig'ini kiriting");
        }
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("Tugash sanasi boshlanishdan oldin bo'lishi mumkin emas");
        }
        return repository.findByIncomeDateBetweenOrderByIncomeDateDescIdDesc(startDate, endDate).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Auditable(action = AuditAction.DELETE, entity = "InvestorIncome")
    public void delete(Long id) {
        InvestorIncome entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Investor kirimi topilmadi: " + id));
        entity.setStatus(Status.DELETED);
        repository.save(entity);
    }

    private InvestorIncomeResponse toResponse(InvestorIncome e) {
        BigDecimal amount = e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO;
        BigDecimal released = releaseRepository.sumByInvestorIncomeId(e.getId());
        if (released == null) {
            released = BigDecimal.ZERO;
        }
        BigDecimal remaining = amount.subtract(released);
        if (remaining.signum() < 0) {
            remaining = BigDecimal.ZERO;
        }
        return InvestorIncomeResponse.builder()
                .id(e.getId())
                .investorName(e.getInvestorName())
                .incomeDate(e.getIncomeDate())
                .amount(amount)
                .releasedAmount(released)
                .remainingAmount(remaining)
                .paymentTypeId(e.getPaymentType() != null ? e.getPaymentType().getId() : null)
                .paymentTypeName(e.getPaymentType() != null ? e.getPaymentType().getName() : null)
                .currency(CurrencyMath.orBase(e.getCurrency()))
                .exchangeRate(e.getExchangeRate())
                .note(e.getNote())
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private BigDecimal rateOrNull(Currency currency, LocalDate date) {
        try {
            return exchangeRateService.rateOn(currency, date);
        } catch (BadRequestException e) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
