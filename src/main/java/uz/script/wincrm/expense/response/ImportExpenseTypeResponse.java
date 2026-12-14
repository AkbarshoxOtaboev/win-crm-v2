package uz.script.wincrm.expense.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import uz.script.wincrm.utils.Status;

@Getter
@Builder
@Schema(name = "Import Expense Type Response")
public class ImportExpenseTypeResponse {

    private Long id;
    private String name;
    private String code;
    private boolean visible;
    private Status status;
}
