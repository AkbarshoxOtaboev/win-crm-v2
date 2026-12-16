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
import uz.script.wincrm.cash.CashSource;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "Cash Conversion DTO")
public class CashConversionDTO {

    @NotNull(message = "Qaysi kassadan (fromPaymentTypeId) shart")
    private Long fromPaymentTypeId;

    @NotNull(message = "Qaysi kassaga (toPaymentTypeId) shart")
    private Long toPaymentTypeId;

    @NotNull(message = "Summa shart")
    @DecimalMin(value = "0.01", message = "Summa 0 dan katta bo'lishi kerak")
    private BigDecimal fromAmount;

    /** Ixtiyoriy: kurs berilgan bo'lsa hisoblab olinadi. */
    @DecimalMin(value = "0.01", message = "Qabul qilinadigan summa 0 dan katta bo'lishi kerak")
    private BigDecimal toAmount;

    /** Valyutalar farq qilsa majburiy (1 USD = exchangeRate UZS). */
    @DecimalMin(value = "0.0001", message = "Kurs 0 dan katta bo'lishi kerak")
    private BigDecimal exchangeRate;

    @NotBlank(message = "Sabab shart")
    @Size(max = 500)
    private String reason;

    @NotNull(message = "Sana shart")
    private LocalDate conversionDate;

    private CashSource cashSource;
}
