package ru.itmo.is.lab3.web.rest;

import jakarta.json.JsonException;
import jakarta.json.bind.JsonbException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import ru.itmo.is.lab3.exception.BusinessException;

import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@Provider
public class UnexpectedExceptionMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOG = Logger.getLogger(UnexpectedExceptionMapper.class.getName());

    @Override
    public Response toResponse(RuntimeException e) {
        if (e instanceof WebApplicationException wae) {
            int status = wae.getResponse().getStatus();
            return ErrorResponses.build(status, "HTTP_" + status, List.of(String.valueOf(e.getMessage())));
        }
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof BusinessException business) {
                return ErrorResponses.of(business);
            }
            if (t instanceof JsonbException || t instanceof JsonException || t instanceof ProcessingException) {
                return ErrorResponses.build(400, "VALIDATION",
                        List.of("Некорректный JSON в теле запроса: " + t.getMessage()));
            }
        }
        String incident = UUID.randomUUID().toString().substring(0, 8);
        LOG.log(Level.SEVERE, "Необработанная ошибка REST API, код " + incident, e);
        return ErrorResponses.build(500, "INTERNAL",
                List.of("Внутренняя ошибка сервера (код " + incident + ")"));
    }
}
