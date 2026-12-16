package uz.script.wincrm.cash.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import uz.script.wincrm.cash.CashSource;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@Schema(name = "Cash Conversion Response")
public class CashConversionResponse {

    private Long id;
    private Long fromPaymentTypeId;
    private String fromPaymentTypeName;
    private Long toPaymentTypeId;
    private String toPaymentTypeName;
    private BigDecimal fromAmount;
    private BigDecimal toAmount;
    private Currency fromCurrency;
    private Currency toCurrency;
    private BigDecimal exchangeRate;
    private String reason;
    private LocalDate conversionDate;
    private Long createdById;
    private String createdByName;
    private CashSource cashSource;
    private Status status;
    private LocalDateTime createdAt;
}
