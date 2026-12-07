package ru.itmo.is.lab3.service;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import ru.itmo.is.lab3.cache.LogCacheStatistics;
import ru.itmo.is.lab3.domain.UserRole;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.exception.AuthenticationException;
import ru.itmo.is.lab3.exception.TranslatePersistenceErrors;
import ru.itmo.is.lab3.exception.UniquenessException;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.mapper.UserMapper;
import ru.itmo.is.lab3.model.AppUser;
import ru.itmo.is.lab3.repository.UserRepository;
import ru.itmo.is.lab3.security.PasswordHasher;
import ru.itmo.is.lab3.transaction.TransactionRunner;

import java.util.List;

@Stateless
@TranslatePersistenceErrors
@LogCacheStatistics
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Неверный логин или пароль";

    @Inject
    private UserRepository users;

    @Inject
    private UserMapper mapper;

    @Inject
    private TransactionRunner tx;

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public UserDto register(String username, String password, String passwordRepeat) {
        String name = username == null ? "" : username.trim();
        if (name.length() < 3 || name.length() > 64) {
            throw new ValidationException("Логин должен содержать от 3 до 64 символов");
        }
        if (!name.matches("[A-Za-z0-9_.-]+")) {
            throw new ValidationException("Логин может содержать только латинские буквы, цифры и символы _ . -");
        }
        if (password == null || password.length() < 4) {
            throw new ValidationException("Пароль должен быть не короче 4 символов");
        }
        if (!password.equals(passwordRepeat)) {
            throw new ValidationException("Пароли не совпадают");
        }
        String hash = PasswordHasher.hash(password.toCharArray());
        return tx.uniqueCheckedWrite(() -> {
            if (users.findByUsername(name).isPresent()) {
                throw new UniquenessException(List.of("Пользователь «" + name + "» уже существует"));
            }
            UserRole role = users.countByRole(UserRole.ADMIN) == 0 ? UserRole.ADMIN : UserRole.USER;
            AppUser user = new AppUser(name, hash, role);
            users.persist(user);
            return mapper.toDto(user);
        });
    }

    public UserDto authenticate(String username, String password) {
        if (username == null || password == null) {
            throw new AuthenticationException(INVALID_CREDENTIALS);
        }
        return users.findByUsername(username.trim())
                .filter(u -> PasswordHasher.verify(password.toCharArray(), u.getPasswordHash()))
                .map(mapper::toDto)
                .orElseThrow(() -> new AuthenticationException(INVALID_CREDENTIALS));
    }
}
