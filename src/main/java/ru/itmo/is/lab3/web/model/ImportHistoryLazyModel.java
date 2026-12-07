package ru.itmo.is.lab3.web.model;

import org.primefaces.model.FilterMeta;
import org.primefaces.model.LazyDataModel;
import org.primefaces.model.SortMeta;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.service.ImportHistoryService;

import java.util.List;
import java.util.Map;

public class ImportHistoryLazyModel extends LazyDataModel<ImportOperationDto> {

    private final ImportHistoryService service;
    private final String actor;

    public ImportHistoryLazyModel(ImportHistoryService service, String actor) {
        this.service = service;
        this.actor = actor;
    }

    @Override
    public int count(Map<String, FilterMeta> filterBy) {
        return Math.toIntExact(service.count(actor));
    }

    @Override
    public List<ImportOperationDto> load(int first, int pageSize, Map<String, SortMeta> sortBy,
                                         Map<String, FilterMeta> filterBy) {
        return service.findPage(actor, first, pageSize);
    }

    @Override
    public String getRowKey(ImportOperationDto operation) {
        return String.valueOf(operation.id());
    }

    @Override
    public ImportOperationDto getRowData(String rowKey) {
        List<ImportOperationDto> rows = getWrappedData();
        return rows == null ? null : rows.stream()
                .filter(operation -> String.valueOf(operation.id()).equals(rowKey))
                .findFirst().orElse(null);
    }
}
