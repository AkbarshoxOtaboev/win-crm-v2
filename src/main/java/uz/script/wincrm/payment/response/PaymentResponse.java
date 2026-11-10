package uz.script.wincrm.payment.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.utils.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@Schema(name = "Payment Response", description = "Payment information returned by the API")
public class PaymentResponse {

    @Schema(description = "Unique payment identifier", example = "1")
    private Long id;

    @Schema(description = "Client ID", example = "1")
    private Long clientId;

    @Schema(description = "Client full name", example = "John Doe")
    private String clientFullName;

    @Schema(description = "User (to'lovni qabul qilgan xodim) ID", example = "1")
    private Long userId;

    @Schema(description = "User (to'lovni qabul qilgan xodim) to'liq ismi", example = "Ali Valiyev")
    private String userFullName;

    @Schema(description = "Sale order ID", example = "1")
    private Long saleOrderId;

    @Schema(description = "Ko‘rinadigan ish nomeri, masalan 1/26", example = "1/26")
    private String orderNumber;

    @Schema(description = "Qaytarilayotgan asl to'lov ID si")
    private Long refundOfId;

    @Schema(description = "Payment type ID", example = "1")
    private Long paymentTypeId;

    @Schema(description = "Payment type name", example = "Naqd pul")
    private String paymentTypeName;

    @Schema(description = "Kassaga tushgan summa (currency da)", example = "1000.00")
    private BigDecimal paymentAmount;

    @Schema(description = "Kassa valyutasi", example = "UZS")
    private Currency currency;

    @Schema(description = "Yopilgan qarz valyutasi", example = "USD")
    private Currency debtCurrency;

    @Schema(description = "To'lov kungi kurs", example = "12850")
    private BigDecimal exchangeRate;

    @Schema(description = "Qarzdan yopilgan summa (debtCurrency da)", example = "500.00")
    private BigDecimal appliedAmount;

    @Schema(description = "Payment date and time", example = "2026-07-04T09:30:15")
    private LocalDateTime paymentDate;

    @Schema(description = "Comment/Notes about the payment")
    private String comment;

    @Schema(description = "Current payment status", example = "ACTIVE")
    private Status status;

    @Schema(description = "Date and time when the payment was created", example = "2026-07-04T09:30:15")
    private LocalDateTime createdAt;

    @Schema(description = "Date and time when the payment was last updated", example = "2026-07-04T11:45:30")
    private LocalDateTime updatedAt;

    @Schema(description = "Username of the user who created the payment", example = "admin")
    private String createdUsername;
}