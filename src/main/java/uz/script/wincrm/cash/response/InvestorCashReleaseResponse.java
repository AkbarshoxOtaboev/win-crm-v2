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
@Schema(name = "Investor Cash Release Response")
public class InvestorCashReleaseResponse {

    private Long id;
    private Long investorIncomeId;
    private String investorName;
    private Long paymentTypeId;
    private String paymentTypeName;
    private BigDecimal amount;
    private Currency currency;
    private CashSource targetCashSource;
    private LocalDate releaseDate;
    private String note;
    private Long createdById;
    private String createdByName;
    private Status status;
    private LocalDateTime createdAt;
}
