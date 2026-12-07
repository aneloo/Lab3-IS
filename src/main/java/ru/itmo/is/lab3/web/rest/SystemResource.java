package ru.itmo.is.lab3.web.rest;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import ru.itmo.is.lab3.dto.SystemStatusDto;
import ru.itmo.is.lab3.exception.ForbiddenException;
import ru.itmo.is.lab3.fault.FaultPoint;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.MonitoringService;

@Path("system")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SystemResource {

    public record FaultChange(FaultPoint fault) {
    }

    public record CacheLogging(boolean enabled) {
    }

    @Inject
    private MonitoringService monitoring;

    @Inject
    private UserSession session;

    @GET
    public SystemStatusDto status() {
        requireAdmin();
        return monitoring.status();
    }

    @PUT
    @Path("fault")
    public SystemStatusDto fault(FaultChange change) {
        requireAdmin();
        monitoring.setFault(change == null ? FaultPoint.NONE : change.fault());
        return monitoring.status();
    }

    @PUT
    @Path("cache-logging")
    public SystemStatusDto cacheLogging(CacheLogging change) {
        requireAdmin();
        monitoring.setCacheStatisticsLogging(change != null && change.enabled());
        return monitoring.status();
    }

    @POST
    @Path("cache-eviction")
    public SystemStatusDto evictCache() {
        requireAdmin();
        monitoring.evictCache();
        return monitoring.status();
    }

    @POST
    @Path("recovery")
    public SystemStatusDto recover() {
        requireAdmin();
        monitoring.recoverImports();
        return monitoring.status();
    }

    private void requireAdmin() {
        if (!session.isAdmin()) {
            throw new ForbiddenException("Недостаточно прав");
        }
    }
}
