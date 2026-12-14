package uz.script.wincrm.cash.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.script.wincrm.cash.dto.InvestorIncomeDTO;
import uz.script.wincrm.cash.response.InvestorIncomeResponse;
import uz.script.wincrm.cash.service.InvestorIncomeService;
import uz.script.wincrm.utils.RestApiResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/investor-incomes")
@RequiredArgsConstructor
@Tag(name = "Investor Income API", description = "Investordan Investor kassasiga kirim")
public class InvestorIncomeController {

    private final InvestorIncomeService service;

    @PostMapping("/create")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    @Operation(summary = "Investordan kirim yaratish")
    public ResponseEntity<?> create(@Valid @RequestBody InvestorIncomeDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RestApiResponse.<InvestorIncomeResponse>builder()
                        .message("Investor kirimi saqlandi")
                        .data(service.create(dto))
                        .build());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    @Operation(summary = "Investor kirimlari ro'yxati")
    public ResponseEntity<?> search(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(RestApiResponse.<List<InvestorIncomeResponse>>builder()
                .message("Investor kirimlari")
                .data(service.search(startDate, endDate))
                .build());
    }

    @DeleteMapping("/delete/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    @Operation(summary = "Investor kirimini o'chirish")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.ok(RestApiResponse.<Void>builder()
                .message("Investor kirimi o'chirildi")
                .build());
    }
}
