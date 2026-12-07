package ru.itmo.is.lab3.mapper;

import org.mapstruct.Mapper;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.model.AppUser;

import java.util.List;

@Mapper
public interface UserMapper {

    UserDto toDto(AppUser entity);

    List<UserDto> toDtoList(List<AppUser> entities);
}
