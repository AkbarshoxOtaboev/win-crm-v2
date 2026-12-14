package uz.script.wincrm.expense.service;

import uz.script.wincrm.expense.dto.ImportExpenseTypeDTO;
import uz.script.wincrm.expense.response.ImportExpenseTypeResponse;

import java.util.List;

public interface ImportExpenseTypeService {

    ImportExpenseTypeResponse create(ImportExpenseTypeDTO dto);

    ImportExpenseTypeResponse update(Long id, ImportExpenseTypeDTO dto);

    ImportExpenseTypeResponse setVisible(Long id, boolean visible);

    /** Barcha turlar (boshqaruv tab). */
    List<ImportExpenseTypeResponse> list();

    /** Faqat visible=true (import modal). */
    List<ImportExpenseTypeResponse> listVisible();

    ImportExpenseTypeResponse findById(Long id);
}
