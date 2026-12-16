package uz.script.wincrm.cash.service;

import uz.script.wincrm.cash.dto.CashConversionDTO;
import uz.script.wincrm.cash.response.CashConversionResponse;

import java.time.LocalDate;
import java.util.List;

public interface CashConversionService {

    CashConversionResponse create(CashConversionDTO dto);

    List<CashConversionResponse> search(LocalDate startDate, LocalDate endDate);
}
