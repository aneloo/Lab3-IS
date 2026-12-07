package ru.itmo.is.lab3.web.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import java.util.Set;

@ApplicationPath("api")
public class RestApplication extends Application {

    @Override
    public Set<Class<?>> getClasses() {
        return Set.of(
                AuthResource.class,
                CreatureResource.class,
                ImportResource.class,
                UserResource.class,
                SystemResource.class,
                BusinessExceptionMapper.class,
                UnexpectedExceptionMapper.class);
    }
}
