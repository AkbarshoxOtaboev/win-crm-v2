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
import uz.script.wincrm.cash.dto.CashConversionDTO;
import uz.script.wincrm.cash.response.CashConversionResponse;
import uz.script.wincrm.cash.service.CashConversionService;
import uz.script.wincrm.utils.RestApiResponse;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/cash-conversions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
@Tag(name = "Cash Conversion API", description = "Kassalar orasida valyuta konvertatsiyasi")
public class CashConversionController {

    private final CashConversionService service;

    @PostMapping("/create")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    @Operation(summary = "Kassa konvertatsiyasini yaratish")
    public ResponseEntity<?> create(@Valid @RequestBody CashConversionDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(RestApiResponse.<CashConversionResponse>builder()
                        .message("Konvertatsiya saqlandi")
                        .data(service.create(dto))
                        .build());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','DIRECTOR')")
    @Operation(summary = "Kassa konvertatsiyalari ro'yxati")
    public ResponseEntity<?> search(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ResponseEntity.ok(RestApiResponse.<List<CashConversionResponse>>builder()
                .message("Kassa konvertatsiyalari")
                .data(service.search(startDate, endDate))
                .build());
    }
}
