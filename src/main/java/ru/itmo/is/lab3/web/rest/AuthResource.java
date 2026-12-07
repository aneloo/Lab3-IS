package ru.itmo.is.lab3.web.rest;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.exception.ValidationException;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.AuthService;
import ru.itmo.is.lab3.service.UserService;

@Path("auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    public record Credentials(String username, String password) {
    }

    @Inject
    private AuthService authService;

    @Inject
    private UserService userService;

    @Inject
    private UserSession session;

    @Context
    private HttpServletRequest request;

    @POST
    @Path("login")
    public UserDto login(Credentials credentials) {
        Credentials c = require(credentials);
        return startSession(authService.authenticate(c.username(), c.password()));
    }

    @POST
    @Path("register")
    public UserDto register(Credentials credentials) {
        Credentials c = require(credentials);
        return startSession(authService.register(c.username(), c.password(), c.password()));
    }

    @POST
    @Path("logout")
    public Response logout() {
        session.logout();
        HttpSession http = request.getSession(false);
        if (http != null) {
            http.invalidate();
        }
        return Response.noContent().build();
    }

    @GET
    @Path("me")
    public UserDto me() {
        return userService.getUser(session.getUsername());
    }

    private UserDto startSession(UserDto user) {
        request.getSession(true);
        request.changeSessionId();
        session.login(user.username(), user.role());
        return user;
    }

    private static Credentials require(Credentials credentials) {
        if (credentials == null) {
            throw new ValidationException("Укажите логин и пароль");
        }
        return credentials;
    }
}
