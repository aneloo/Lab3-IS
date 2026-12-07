package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.domain.UserRole;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.exception.ConflictException;
import ru.itmo.is.lab3.exception.ForbiddenException;
import ru.itmo.is.lab3.exception.NotFoundException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.mapper.UserMapper;
import ru.itmo.is.lab3.model.AppUser;
import ru.itmo.is.lab3.repository.UserRepository;
import ru.itmo.is.lab3.transaction.TransactionRunner;

import java.util.List;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class UserService {

    @Inject
    private UserRepository users;

    @Inject
    private UserMapper mapper;

    @Inject
    private TransactionRunner tx;

    public UserDto getUser(String username) {
        return mapper.toDto(requireUser(username));
    }

    public List<UserDto> findAll(String actor) {
        requireAdmin(actor);
        return mapper.toDtoList(users.findAll());
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public UserDto changeRole(long userId, UserRole role, String actor) {
        if (role == null) {
            throw new ValidationException("Укажите роль: ADMIN или USER");
        }
        return tx.uniqueCheckedWrite(() -> {
            requireAdmin(actor);
            AppUser user = users.findByIdForUpdate(userId)
                    .orElseThrow(() -> new NotFoundException("Пользователь #" + userId + " не найден"));
            if (user.getRole() != role) {
                if (user.isAdmin() && users.countByRole(UserRole.ADMIN) <= 1) {
                    throw new ConflictException("Нельзя снять роль с последнего администратора");
                }
                user.setRole(role);
                users.flush();
            }
            return mapper.toDto(user);
        });
    }

    private AppUser requireUser(String username) {
        if (username == null) {
            throw new ForbiddenException("Пользователь не найден, войдите заново");
        }
        return users.findByUsername(username)
                .orElseThrow(() -> new ForbiddenException("Пользователь не найден, войдите заново"));
    }

    private void requireAdmin(String actor) {
        if (!requireUser(actor).isAdmin()) {
            throw new ForbiddenException("Операция доступна только администратору");
        }
    }
}
