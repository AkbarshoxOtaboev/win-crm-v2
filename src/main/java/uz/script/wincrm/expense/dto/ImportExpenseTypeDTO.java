package uz.script.wincrm.expense.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "Import Expense Type DTO")
public class ImportExpenseTypeDTO {

    @NotBlank(message = "Nom kiritilishi shart")
    @Size(max = 150, message = "Nom 150 belgidan oshmasin")
    @Schema(description = "Import xarajat turi nomi", example = "Transport", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "Modalda ko'rinsinmi. Null bo'lsa o'zgarmaydi / create da true")
    private Boolean visible;
}
