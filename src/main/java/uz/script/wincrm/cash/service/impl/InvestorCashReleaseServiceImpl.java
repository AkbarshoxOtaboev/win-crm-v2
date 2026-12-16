package uz.script.wincrm.cash.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.audit.AuditAction;
import uz.script.wincrm.audit.Auditable;
import uz.script.wincrm.cash.CashSource;
import uz.script.wincrm.cash.CashSourceAccess;
import uz.script.wincrm.cash.InvestorCashRelease;
import uz.script.wincrm.cash.InvestorIncome;
import uz.script.wincrm.cash.dto.InvestorCashReleaseDTO;
import uz.script.wincrm.cash.repository.InvestorCashReleaseRepository;
import uz.script.wincrm.cash.repository.InvestorIncomeRepository;
import uz.script.wincrm.cash.response.InvestorCashReleaseResponse;
import uz.script.wincrm.cash.service.CashAvailabilityService;
import uz.script.wincrm.cash.service.InvestorCashReleaseService;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.currency.CurrencyMath;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ForbiddenException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.payment.PaymentType;
import uz.script.wincrm.security.CustomUserDetails;
import uz.script.wincrm.users.User;
import uz.script.wincrm.users.repository.UserRepository;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class InvestorCashReleaseServiceImpl implements InvestorCashReleaseService {

    private final InvestorCashReleaseRepository repository;
    private final InvestorIncomeRepository investorIncomeRepository;
    private final UserRepository userRepository;
    private final CashAvailabilityService cashAvailabilityService;

    @Override
    @Auditable(action = AuditAction.CREATE, entity = "InvestorCashRelease")
    public InvestorCashReleaseResponse create(InvestorCashReleaseDTO dto) {
        if (!CashSourceAccess.canUseInvestorCash()) {
            throw new ForbiddenException("Investor kassasidan faqat direktor yoki super admin o'tkazishi mumkin");
        }
        CashSource target = dto.getTargetCashSource();
        if (target != CashSource.OPERATIONAL && target != CashSource.VAULT) {
            throw new BadRequestException("Maqsad kassa faqat Operatsion yoki Rahbar bo'lishi mumkin");
        }
        if (target == CashSource.VAULT) {
            CashSourceAccess.resolve(CashSource.VAULT);
        }

        InvestorIncome income = investorIncomeRepository.findById(dto.getInvestorIncomeId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Investor kirimi topilmadi: " + dto.getInvestorIncomeId()));
        PaymentType type = income.getPaymentType();
        if (type == null) {
            throw new BadRequestException("Investor kirimida kassa turi yo'q");
        }
        Currency currency = CurrencyMath.orBase(income.getCurrency() != null ? income.getCurrency() : type.getCurrency());
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("Summa 0 dan katta bo'lishi kerak");
        }

        BigDecimal already = repository.sumByInvestorIncomeId(income.getId());
        if (already == null) {
            already = BigDecimal.ZERO;
        }
        BigDecimal incomeAmount = income.getAmount() != null ? income.getAmount() : BigDecimal.ZERO;
        BigDecimal remaining = incomeAmount.subtract(already);
        if (amount.compareTo(remaining) > 0) {
            throw new BadRequestException("O'tkazma qoldiqdan oshib ketdi: qolgan "
                    + remaining.stripTrailingZeros().toPlainString() + " " + currency);
        }

        cashAvailabilityService.requireEnough(type, amount, BigDecimal.ZERO, "kassaga berish", CashSource.INVESTOR);

        String note = dto.getNote() != null ? dto.getNote().trim() : "";
        if (note.isEmpty()) {
            note = null;
        }

        InvestorCashRelease entity = InvestorCashRelease.builder()
                .investorIncome(income)
                .paymentType(type)
                .amount(amount)
                .currency(currency)
                .targetCashSource(target)
                .releaseDate(dto.getReleaseDate())
                .note(note)
                .createdBy(currentUser())
                .status(Status.ACTIVE)
                .build();
        return toResponse(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvestorCashReleaseResponse> search(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BadRequestException("Sana oralig'ini kiriting");
        }
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("Tugash sanasi boshlanishdan oldin bo'lishi mumkin emas");
        }
        return repository.findByReleaseDateBetweenOrderByReleaseDateDescIdDesc(startDate, endDate).stream()
                .map(this::toResponse)
                .toList();
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails details)) {
            throw new ForbiddenException("Foydalanuvchi aniqlanmadi");
        }
        return userRepository.findById(details.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + details.getId()));
    }

    private InvestorCashReleaseResponse toResponse(InvestorCashRelease e) {
        User creator = e.getCreatedBy();
        String creatorName = creator == null ? null
                : (creator.getFullName() != null && !creator.getFullName().isBlank()
                ? creator.getFullName() : creator.getUsername());
        InvestorIncome income = e.getInvestorIncome();
        return InvestorCashReleaseResponse.builder()
                .id(e.getId())
                .investorIncomeId(income != null ? income.getId() : null)
                .investorName(income != null ? income.getInvestorName() : null)
                .paymentTypeId(e.getPaymentType() != null ? e.getPaymentType().getId() : null)
                .paymentTypeName(e.getPaymentType() != null ? e.getPaymentType().getName() : null)
                .amount(e.getAmount())
                .currency(CurrencyMath.orBase(e.getCurrency()))
                .targetCashSource(e.getTargetCashSource())
                .releaseDate(e.getReleaseDate())
                .note(e.getNote())
                .createdById(creator != null ? creator.getId() : null)
                .createdByName(creatorName)
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
