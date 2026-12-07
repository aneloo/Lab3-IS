package ru.itmo.is.lab3.web.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import ru.itmo.is.lab3.dto.BookCreatureDto;
import ru.itmo.is.lab3.dto.CreatureRequest;
import ru.itmo.is.lab3.dto.PageDto;
import ru.itmo.is.lab3.parser.CreatureJsonParser;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.BookCreatureService;
import ru.itmo.is.lab3.service.CreatureDeletionService;
import ru.itmo.is.lab3.service.CreatureQuery;

import java.io.InputStream;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

@Path("creatures")
@Produces(MediaType.APPLICATION_JSON)
public class CreatureResource {

    @Inject
    private BookCreatureService service;

    @Inject
    private CreatureDeletionService deletion;

    @Inject
    private CreatureJsonParser parser;

    @Inject
    private UserSession session;

    @GET
    public PageDto<BookCreatureDto> list(@QueryParam("name") String name,
                                         @QueryParam("cityName") String cityName,
                                         @QueryParam("first") @DefaultValue("0") int first,
                                         @QueryParam("size") @DefaultValue("50") int size) {
        Map<String, String> filters = new HashMap<>();
        if (name != null) {
            filters.put("name", name);
        }
        if (cityName != null) {
            filters.put("cityName", cityName);
        }
        CreatureQuery query = new CreatureQuery(Math.max(0, first), Math.max(1, Math.min(size, 500)),
                "id", true, filters);
        return new PageDto<>(service.findPage(query), service.count(query));
    }

    @GET
    @Path("{id}")
    public BookCreatureDto get(@PathParam("id") long id) {
        return service.getById(id);
    }

    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response create(InputStream body) {
        BookCreatureDto data = parser.parseCreature(RequestBodies.readUtf8(body));
        BookCreatureDto created = service.create(CreatureRequest.withNewObjects(data), session.getUsername());
        return Response.created(URI.create("creatures/" + created.getId())).entity(created).build();
    }

    @PUT
    @Path("{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public BookCreatureDto update(@PathParam("id") long id, @QueryParam("version") Long version,
                                  InputStream body) {
        BookCreatureDto data = parser.parseCreature(RequestBodies.readUtf8(body));
        return service.replace(id, version, data, session.getUsername());
    }

    @DELETE
    @Path("{id}")
    public Response delete(@PathParam("id") long id) {
        deletion.delete(id, session.getUsername());
        return Response.noContent().build();
    }
}
