package uz.script.wincrm.expense.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.script.wincrm.expense.dto.ImportExpenseTypeDTO;
import uz.script.wincrm.expense.response.ImportExpenseTypeResponse;
import uz.script.wincrm.expense.service.ImportExpenseTypeService;
import uz.script.wincrm.utils.RestApiResponse;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/import-expense-types")
@RequiredArgsConstructor
@Tag(name = "Import Expense Type API", description = "Import xarajat turlari (Yo'l haqi, Boj va boshqalar)")
public class ImportExpenseTypeController {

    private final ImportExpenseTypeService service;

    @PostMapping("/create")
    @PreAuthorize("hasAuthority('EXPENSE_CREATE')")
    @Operation(summary = "Yangi import xarajat turi")
    public ResponseEntity<?> create(@Valid @RequestBody ImportExpenseTypeDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RestApiResponse.<ImportExpenseTypeResponse>builder()
                        .message("Import xarajat turi yaratildi")
                        .data(service.create(dto))
                        .build());
    }

    @PutMapping("/update/{id}")
    @PreAuthorize("hasAuthority('EXPENSE_EDIT')")
    @Operation(summary = "Import xarajat turini tahrirlash")
    public ResponseEntity<?> update(@PathVariable Long id, @Valid @RequestBody ImportExpenseTypeDTO dto) {
        return ResponseEntity.ok(RestApiResponse.<ImportExpenseTypeResponse>builder()
                .message("Import xarajat turi yangilandi")
                .data(service.update(id, dto))
                .build());
    }

    @PutMapping("/{id}/visible")
    @PreAuthorize("hasAuthority('EXPENSE_EDIT')")
    @Operation(summary = "Import turini modalda ko'rsatish / yashirish")
    public ResponseEntity<?> setVisible(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        Boolean visible = body != null ? body.get("visible") : null;
        if (visible == null) {
            return ResponseEntity.badRequest()
                    .body(RestApiResponse.builder().message("visible maydoni shart").build());
        }
        return ResponseEntity.ok(RestApiResponse.<ImportExpenseTypeResponse>builder()
                .message(visible ? "Tur ko'rinadigan qilindi" : "Tur yashirildi")
                .data(service.setVisible(id, visible))
                .build());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('EXPENSE_VIEW')")
    @Operation(summary = "Import xarajat turlari. visibleOnly=true — faqat modal uchun")
    public ResponseEntity<?> list(@RequestParam(required = false, defaultValue = "false") boolean visibleOnly) {
        List<ImportExpenseTypeResponse> data = visibleOnly ? service.listVisible() : service.list();
        return ResponseEntity.ok(RestApiResponse.<List<ImportExpenseTypeResponse>>builder()
                .message("Import xarajat turlari")
                .data(data)
                .build());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('EXPENSE_VIEW')")
    @Operation(summary = "Import xarajat turi")
    public ResponseEntity<?> findById(@PathVariable Long id) {
        return ResponseEntity.ok(RestApiResponse.<ImportExpenseTypeResponse>builder()
                .message("Import xarajat turi")
                .data(service.findById(id))
                .build());
    }
}
