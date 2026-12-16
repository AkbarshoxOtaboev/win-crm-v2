package uz.script.wincrm.cash.service;

import uz.script.wincrm.cash.dto.InvestorCashReleaseDTO;
import uz.script.wincrm.cash.response.InvestorCashReleaseResponse;

import java.time.LocalDate;
import java.util.List;

public interface InvestorCashReleaseService {

    InvestorCashReleaseResponse create(InvestorCashReleaseDTO dto);

    List<InvestorCashReleaseResponse> search(LocalDate startDate, LocalDate endDate);
}
