package uz.script.wincrm.cash.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import uz.script.wincrm.cash.CashSource;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "Investor Cash Release DTO")
public class InvestorCashReleaseDTO {

    @NotNull(message = "Investor kirimi shart")
    private Long investorIncomeId;

    @NotNull(message = "Summa shart")
    @DecimalMin(value = "0.01", message = "Summa 0 dan katta bo'lishi kerak")
    private BigDecimal amount;

    /** OPERATIONAL yoki VAULT. */
    @NotNull(message = "Maqsad kassa (targetCashSource) shart")
    private CashSource targetCashSource;

    @NotNull(message = "Sana shart")
    private LocalDate releaseDate;

    @Size(max = 500)
    private String note;
}
