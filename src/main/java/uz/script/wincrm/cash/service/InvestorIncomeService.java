package uz.script.wincrm.cash.service;

import uz.script.wincrm.cash.dto.InvestorIncomeDTO;
import uz.script.wincrm.cash.response.InvestorIncomeResponse;

import java.time.LocalDate;
import java.util.List;

public interface InvestorIncomeService {

    InvestorIncomeResponse create(InvestorIncomeDTO dto);

    List<InvestorIncomeResponse> search(LocalDate startDate, LocalDate endDate);

    void delete(Long id);
}
