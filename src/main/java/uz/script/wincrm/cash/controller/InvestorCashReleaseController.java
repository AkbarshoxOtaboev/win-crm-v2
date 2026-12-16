package uz.script.wincrm.cash.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.script.wincrm.cash.dto.InvestorCashReleaseDTO;
import uz.script.wincrm.cash.response.InvestorCashReleaseResponse;
import uz.script.wincrm.cash.service.InvestorCashReleaseService;
import uz.script.wincrm.utils.RestApiResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/investor-cash-releases")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
@Tag(name = "Investor Cash Release API", description = "Investor kassasidan Operatsion/Rahbar kassasiga o'tkazma")
public class InvestorCashReleaseController {

    private final InvestorCashReleaseService service;

    @PostMapping("/create")
    @Operation(summary = "Investordan kassaga o'tkazish")
    public ResponseEntity<?> create(@Valid @RequestBody InvestorCashReleaseDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RestApiResponse.<InvestorCashReleaseResponse>builder()
                        .message("Kassaga o'tkazildi")
                        .data(service.create(dto))
                        .build());
    }

    @GetMapping
    @Operation(summary = "Investordan kassaga o'tkazmalar ro'yxati")
    public ResponseEntity<?> search(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(RestApiResponse.<List<InvestorCashReleaseResponse>>builder()
                .message("Investordan kassaga o'tkazmalar")
                .data(service.search(startDate, endDate))
                .build());
    }
}
