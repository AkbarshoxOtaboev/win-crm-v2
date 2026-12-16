package uz.script.wincrm.cash.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.audit.AuditAction;
import uz.script.wincrm.audit.Auditable;
import uz.script.wincrm.cash.CashConversion;
import uz.script.wincrm.cash.CashSource;
import uz.script.wincrm.cash.CashSourceAccess;
import uz.script.wincrm.cash.dto.CashConversionDTO;
import uz.script.wincrm.cash.repository.CashConversionRepository;
import uz.script.wincrm.cash.response.CashConversionResponse;
import uz.script.wincrm.cash.service.CashAvailabilityService;
import uz.script.wincrm.cash.service.CashConversionService;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.currency.CurrencyMath;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ForbiddenException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.payment.PaymentType;
import uz.script.wincrm.payment.repository.PaymentTypeRepository;
import uz.script.wincrm.security.CustomUserDetails;
import uz.script.wincrm.users.User;
import uz.script.wincrm.users.repository.UserRepository;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CashConversionServiceImpl implements CashConversionService {

    private final CashConversionRepository repository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final UserRepository userRepository;
    private final CashAvailabilityService cashAvailabilityService;

    @Override
    @Auditable(action = AuditAction.CREATE, entity = "CashConversion")
    public CashConversionResponse create(CashConversionDTO dto) {
        if (dto.getFromPaymentTypeId().equals(dto.getToPaymentTypeId())) {
            throw new BadRequestException("Bir xil kassaga konvertatsiya qilib bo'lmaydi");
        }
        String reason = dto.getReason() != null ? dto.getReason().trim() : "";
        if (reason.isEmpty()) {
            throw new BadRequestException("Sabab shart");
        }
        if (reason.length() > 500) {
            throw new BadRequestException("Sabab 500 belgidan oshmasligi kerak");
        }
        PaymentType from = findType(dto.getFromPaymentTypeId());
        PaymentType to = findType(dto.getToPaymentTypeId());
        Currency fromCurrency = CurrencyMath.orBase(from.getCurrency());
        Currency toCurrency = CurrencyMath.orBase(to.getCurrency());

        BigDecimal fromAmount = dto.getFromAmount();
        if (fromAmount == null || fromAmount.signum() <= 0) {
            throw new BadRequestException("Summa 0 dan katta bo'lishi kerak");
        }

        BigDecimal toAmount;
        BigDecimal rate;
        if (fromCurrency == toCurrency) {
            toAmount = fromAmount;
            rate = null;
        } else {
            rate = dto.getExchangeRate();
            if (rate == null || rate.signum() <= 0) {
                throw new BadRequestException("Valyutalar farq qilsa kurs (exchangeRate) 0 dan katta bo'lishi shart");
            }
            toAmount = dto.getToAmount();
            if (toAmount == null) {
                toAmount = fromCurrency.isBase()
                        ? fromAmount.divide(rate, 2, RoundingMode.HALF_UP)
                        : fromAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            }
            if (toAmount.signum() <= 0) {
                throw new BadRequestException("Qabul qilinadigan summa 0 dan katta bo'lishi kerak");
            }
        }

        CashSource cashSource = CashSourceAccess.resolve(
                dto.getCashSource() != null ? dto.getCashSource() : CashSource.OPERATIONAL);
        cashAvailabilityService.requireEnough(from, fromAmount, BigDecimal.ZERO, "konvertatsiya qilish", cashSource);

        CashConversion entity = CashConversion.builder()
                .fromPaymentType(from)
                .toPaymentType(to)
                .fromAmount(fromAmount)
                .toAmount(toAmount)
                .fromCurrency(fromCurrency)
                .toCurrency(toCurrency)
                .exchangeRate(rate)
                .reason(reason)
                .conversionDate(dto.getConversionDate())
                .createdBy(currentUser())
                .cashSource(cashSource)
                .status(Status.ACTIVE)
                .build();
        return toResponse(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CashConversionResponse> search(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BadRequestException("Sana oralig'ini kiriting");
        }
        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("Tugash sanasi boshlanishdan oldin bo'lishi mumkin emas");
        }
        return repository.findByConversionDateBetweenOrderByConversionDateDescIdDesc(startDate, endDate).stream()
                .map(this::toResponse)
                .toList();
    }

    private PaymentType findType(Long id) {
        return paymentTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment type not found: " + id));
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails details)) {
            throw new ForbiddenException("Foydalanuvchi aniqlanmadi");
        }
        Long id = details.getId();
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private CashConversionResponse toResponse(CashConversion e) {
        User creator = e.getCreatedBy();
        String creatorName = creator == null ? null
                : (creator.getFullName() != null && !creator.getFullName().isBlank()
                ? creator.getFullName() : creator.getUsername());
        return CashConversionResponse.builder()
                .id(e.getId())
                .fromPaymentTypeId(e.getFromPaymentType() != null ? e.getFromPaymentType().getId() : null)
                .fromPaymentTypeName(e.getFromPaymentType() != null ? e.getFromPaymentType().getName() : null)
                .toPaymentTypeId(e.getToPaymentType() != null ? e.getToPaymentType().getId() : null)
                .toPaymentTypeName(e.getToPaymentType() != null ? e.getToPaymentType().getName() : null)
                .fromAmount(e.getFromAmount())
                .toAmount(e.getToAmount())
                .fromCurrency(CurrencyMath.orBase(e.getFromCurrency()))
                .toCurrency(CurrencyMath.orBase(e.getToCurrency()))
                .exchangeRate(e.getExchangeRate())
                .reason(e.getReason())
                .conversionDate(e.getConversionDate())
                .createdById(creator != null ? creator.getId() : null)
                .createdByName(creatorName)
                .cashSource(e.getCashSource())
                .status(e.getStatus())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
