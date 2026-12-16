package uz.script.wincrm.cash.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@Schema(name = "Investor Income Response")
public class InvestorIncomeResponse {

    private Long id;
    private String investorName;
    private LocalDate incomeDate;
    private BigDecimal amount;
    /** Shu kirimdan kassaga o'tkazilgan jami. */
    private BigDecimal releasedAmount;
    /** amount - releasedAmount. */
    private BigDecimal remainingAmount;
    private Long paymentTypeId;
    private String paymentTypeName;
    private Currency currency;
    private BigDecimal exchangeRate;
    private String note;
    private Status status;
    private LocalDateTime createdAt;
}
