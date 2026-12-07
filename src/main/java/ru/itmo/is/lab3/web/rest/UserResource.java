package ru.itmo.is.lab3.web.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import ru.itmo.is.lab3.domain.UserRole;
import ru.itmo.is.lab3.dto.UserDto;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.UserService;

import java.util.List;

@Path("users")
@Produces(MediaType.APPLICATION_JSON)
public class UserResource {

    public record RoleChange(UserRole role) {
    }

    @Inject
    private UserService service;

    @Inject
    private UserSession session;

    @GET
    public List<UserDto> list() {
        return service.findAll(session.getUsername());
    }

    @PUT
    @Path("{id}/role")
    @Consumes(MediaType.APPLICATION_JSON)
    public UserDto changeRole(@PathParam("id") long id, RoleChange change) {
        return service.changeRole(id, change == null ? null : change.role(), session.getUsername());
    }
}
