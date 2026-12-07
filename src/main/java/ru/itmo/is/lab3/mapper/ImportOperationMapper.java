package ru.itmo.is.lab3.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.model.ImportOperation;

import java.util.List;

@Mapper
public interface ImportOperationMapper {

    @Mapping(target = "username", source = "user.username")
    ImportOperationDto toDto(ImportOperation entity);

    List<ImportOperationDto> toDtoList(List<ImportOperation> entities);
}
