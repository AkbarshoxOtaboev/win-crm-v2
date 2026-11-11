package uz.script.wincrm.sale.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "SaleOrderItem DTO", description = "Sale Order Item data transfer object for creating and updating")
public class SaleOrderItemDTO {

    @NotNull(message = "Warehouse ID is required")
    @Schema(description = "Warehouse ID", example = "1", required = true)
    private Long warehouseId;

    @NotNull(message = "Sale Order ID is required")
    @Schema(description = "Sale Order ID", example = "1", required = true)
    private Long saleOrderId;

    @NotNull(message = "Client ID is required")
    @Schema(description = "Client ID", example = "1", required = true)
    private Long clientId;

    @NotNull(message = "Goods ID is required")
    @Schema(description = "Goods/Product ID", example = "1", required = true)
    private Long goodsId;

    @NotNull(message = "Price cost is required")
    @DecimalMin(value = "0.0", inclusive = true, message = "Price cost must not be negative")
    @Schema(description = "Cost price of the product", example = "1000.00", required = true)
    private BigDecimal priceCost;

    @NotNull(message = "Price selling is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Price selling must be greater than 0")
    @Schema(description = "Selling price of the product", example = "1500.00", required = true)
    private BigDecimal priceSelling;

    @Schema(description = "Product width")
    private BigDecimal width;

    @Schema(description = "Product height")
    private BigDecimal height;

    @NotNull(message = "Count is required")
    @DecimalMin(value = "0.0", message = "Count must be greater than 0")
    @Schema(description = """
            Product count to be sold
            ⭐ IMPORTANT: This count will be validated against warehouse stock!
            If warehouse has 10 items and you request 12, the request will be rejected!
            """, example = "5", required = true)
    private BigDecimal count;

    @Schema(description = "Oyna kesish: kesuv qalinligi, mm; berilmasa sozlamadagi qiymat", example = "3")
    @DecimalMin("0")
    @DecimalMax("50")
    private BigDecimal cutKerfMm;

    @Schema(description = "Oyna kesish: bo'lakni 90° burish mumkinmi; berilmasa - mumkin")
    private Boolean cutAllowRotate;

    @Schema(description = "Foydali qoldiqning minimal tomoni, sm")
    @DecimalMin("0")
    private BigDecimal cutMinRemnantCm;

    @Schema(description = "Kesishda tanlanishi mumkin bo'lgan list mahsulotlari, vergul bilan")
    private String cutCandidateGoodsIds;

    @Schema(description = "Kesish kategoriyasi. Optimizatsiya shu kategoriyadagi listlardan tanlaydi")
    private Long cutCategoryId;

    @Schema(description = "Steklo paket qavati: 2 yoki 3. Bo'sh bo'lsa oddiy kesish", example = "2")
    @Min(2)
    @Max(3)
    private Integer glassLayers;

    @Schema(description = "Steklo paket: distansion ramka kengligi, mm", example = "16")
    @Min(1)
    @Max(80)
    private Integer spacerWidthMm;

    @Schema(description = "Steklo paket: germetik chuqurligi a, mm", example = "5")
    @Min(1)
    @Max(30)
    private Integer sealantDepthMm;

    private Long formulaId;

    @Schema(description = "Rahbar metr narxini qo'lda yozganda. Sotuvchi yuborsa e'tiborsiz")
    private BigDecimal meterPrice;

    @Schema(description = "Oyna kesish summasi qo'lda yozilganda")
    private BigDecimal glassAmount;

    @Schema(description = "Har bir oyna qatlamining kv narxi, formula tartibida. Berilsa glassAmount shundan hisoblanadi")
    private List<BigDecimal> glassLayerPrices;

    @Schema(description = "Metr narxi o'zgarganda sabab")
    private String priceNote;

    @NotNull(message = "Arrival date is required")
    @Schema(description = "Product arrival date and time", required = true)
    private LocalDateTime arrivalDate;
}