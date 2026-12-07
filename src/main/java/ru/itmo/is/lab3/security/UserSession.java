package ru.itmo.is.lab3.security;

import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;
import ru.itmo.is.lab3.domain.UserRole;

import java.io.Serializable;

@Named
@SessionScoped
public class UserSession implements Serializable {

    private String username;
    private UserRole role;

    public boolean isLoggedIn() {
        return username != null;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public String getUsername() {
        return username;
    }

    public UserRole getRole() {
        return role;
    }

    public void login(String username, UserRole role) {
        this.username = username;
        this.role = role;
    }

    public void updateRole(UserRole role) {
        this.role = role;
    }

    public void logout() {
        this.username = null;
        this.role = null;
    }
}
