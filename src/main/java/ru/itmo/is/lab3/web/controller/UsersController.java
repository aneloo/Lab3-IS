package ru.itmo.is.lab3.web.controller;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import ru.itmo.is.lab3.domain.UserRole;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.UserService;
import ru.itmo.is.lab3.web.message.FacesMessages;

import java.io.Serializable;
import java.util.List;

@Named("usersController")
@ViewScoped
public class UsersController implements Serializable {

    @Inject
    private UserService service;

    @Inject
    private UserSession userSession;

    private List<UserDto> users = List.of();

    @PostConstruct
    public void load() {
        users = userSession.isAdmin() ? service.findAll(userSession.getUsername()) : List.of();
    }

    public void makeAdmin(long id) {
        changeRole(id, UserRole.ADMIN);
    }

    public void makeUser(long id) {
        changeRole(id, UserRole.USER);
    }

    private void changeRole(long id, UserRole role) {
        UserDto updated = service.changeRole(id, role, userSession.getUsername());
        FacesMessages.info("Пользователь «" + updated.username() + "» теперь " + updated.role());
        if (updated.username().equals(userSession.getUsername())) {
            userSession.updateRole(updated.role());
        }
        load();
    }

    public List<UserDto> getUsers() {
        return users;
    }

    public String getCurrentUser() {
        return userSession.getUsername();
    }
}
