package ru.itmo.is.lab3.web.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.dto.ImportOperationDto;
import ru.itmo.is.lab3.dto.ImportResultDto;
import ru.itmo.is.lab3.dto.PageDto;
import ru.itmo.is.lab3.dto.StoredFileDto;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.ImportHistoryService;
import ru.itmo.is.lab3.service.ImportService;

import java.io.InputStream;

@Path("imports")
@Produces(MediaType.APPLICATION_JSON)
public class ImportResource {

    @Inject
    private ImportService importService;

    @Inject
    private ImportHistoryService history;

    @Inject
    private UserSession session;

    @Inject
    private AppSettings settings;

    @POST
    @Consumes({MediaType.APPLICATION_JSON, MediaType.APPLICATION_OCTET_STREAM, MediaType.TEXT_PLAIN})
    public Response importFile(@HeaderParam("X-File-Name") String fileName, InputStream body) {
        byte[] content = RequestBodies.readLimited(body, settings.importMaxBytes());
        ImportResultDto result = importService.importFile(fileName, content, session.getUsername());
        int status = result.isSuccess() ? Response.Status.CREATED.getStatusCode()
                : ErrorResponses.status(result.errorType());
        return Response.status(status).entity(result).build();
    }

    @GET
    @Path("{id}/file")
    @Produces(MediaType.APPLICATION_JSON)
    public Response file(@PathParam("id") long id) {
        StoredFileDto file = importService.downloadFile(id, session.getUsername());
        return Response.ok(file.content())
                .header("Content-Disposition", "attachment; filename=\"import-" + id + ".json\"")
                .build();
    }

    @GET
    public PageDto<ImportOperationDto> list(@QueryParam("first") @DefaultValue("0") int first,
                                            @QueryParam("size") @DefaultValue("50") int size) {
        String actor = session.getUsername();
        int pageSize = Math.max(1, Math.min(size, 500));
        return new PageDto<>(history.findPage(actor, Math.max(0, first), pageSize), history.count(actor));
    }
}
