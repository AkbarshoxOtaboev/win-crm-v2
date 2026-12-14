package uz.script.wincrm.expense.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.script.wincrm.exceptions.BadRequestException;
import uz.script.wincrm.exceptions.ResourceNotFoundException;
import uz.script.wincrm.expense.ImportExpenseType;
import uz.script.wincrm.expense.dto.ImportExpenseTypeDTO;
import uz.script.wincrm.expense.repository.ImportExpenseTypeRepository;
import uz.script.wincrm.expense.response.ImportExpenseTypeResponse;
import uz.script.wincrm.expense.service.ImportExpenseTypeService;
import uz.script.wincrm.utils.Status;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ImportExpenseTypeServiceImpl implements ImportExpenseTypeService {

    private final ImportExpenseTypeRepository repository;

    @Override
    public ImportExpenseTypeResponse create(ImportExpenseTypeDTO dto) {
        String name = trimName(dto.getName());
        if (repository.existsByNameIgnoreCase(name)) {
            throw new BadRequestException("Bunday import xarajat turi allaqachon mavjud");
        }
        boolean visible = dto.getVisible() == null || dto.getVisible();
        ImportExpenseType entity = ImportExpenseType.builder()
                .name(name)
                .visible(visible)
                .status(Status.ACTIVE)
                .build();
        return toResponse(repository.save(entity));
    }

    @Override
    public ImportExpenseTypeResponse update(Long id, ImportExpenseTypeDTO dto) {
        ImportExpenseType entity = find(id);
        String name = trimName(dto.getName());
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BadRequestException("Bunday import xarajat turi allaqachon mavjud");
        }
        entity.setName(name);
        if (dto.getVisible() != null) {
            entity.setVisible(dto.getVisible());
        }
        return toResponse(repository.save(entity));
    }

    @Override
    public ImportExpenseTypeResponse setVisible(Long id, boolean visible) {
        ImportExpenseType entity = find(id);
        entity.setVisible(visible);
        return toResponse(repository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImportExpenseTypeResponse> list() {
        return repository.findAllByOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImportExpenseTypeResponse> listVisible() {
        return repository.findByVisibleTrueOrderByIdAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ImportExpenseTypeResponse findById(Long id) {
        return toResponse(find(id));
    }

    private ImportExpenseType find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Import xarajat turi topilmadi: " + id));
    }

    private static String trimName(String name) {
        String value = name != null ? name.trim() : "";
        if (value.isEmpty()) {
            throw new BadRequestException("Nom kiritilishi shart");
        }
        return value;
    }

    private ImportExpenseTypeResponse toResponse(ImportExpenseType entity) {
        return ImportExpenseTypeResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .code(entity.getCode())
                .visible(entity.isVisible())
                .status(entity.getStatus())
                .build();
    }
}
