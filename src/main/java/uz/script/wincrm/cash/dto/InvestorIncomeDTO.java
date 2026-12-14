package uz.script.wincrm.cash.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "Investor Income DTO")
public class InvestorIncomeDTO {

    @NotBlank(message = "Investor nomi shart")
    @Size(max = 255)
    private String investorName;

    @NotNull(message = "Sana shart")
    private LocalDate incomeDate;

    @NotNull(message = "Summa shart")
    @DecimalMin(value = "0.01", message = "Summa 0 dan katta bo'lishi kerak")
    private BigDecimal amount;

    @NotNull(message = "Valyuta / kassa turi shart")
    private Long paymentTypeId;

    @Size(max = 500)
    private String note;
}
