package ru.itmo.is.lab3.web.rest;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import ru.itmo.is.lab3.dto.ErrorDto;
import ru.itmo.is.lab3.dto.ImportErrorType;
import ru.itmo.is.lab3.exception.AuthenticationException;
import ru.itmo.is.lab3.exception.BusinessException;
import ru.itmo.is.lab3.exception.ConflictException;
import ru.itmo.is.lab3.exception.DataIntegrityException;
import ru.itmo.is.lab3.exception.ForbiddenException;
import ru.itmo.is.lab3.exception.NotFoundException;
import ru.itmo.is.lab3.exception.ServiceBusyException;
import ru.itmo.is.lab3.exception.ServiceUnavailableException;
import ru.itmo.is.lab3.exception.UniquenessException;

import java.util.List;

final class ErrorResponses {

    private ErrorResponses() {
    }

    static Response of(BusinessException e) {
        return build(status(e), code(e), e.getMessages());
    }

    static Response build(int status, String code, List<String> messages) {
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErrorDto(code, messages))
                .build();
    }

    static int status(ImportErrorType type) {
        return switch (type) {
            case VALIDATION -> 422;
            case UNIQUENESS, CONFLICT -> 409;
            case BUSY, UNAVAILABLE -> 503;
            case INTERNAL -> 500;
        };
    }

    private static int status(BusinessException e) {
        if (e instanceof NotFoundException) return 404;
        if (e instanceof UniquenessException || e instanceof ConflictException
                || e instanceof DataIntegrityException) return 409;
        if (e instanceof AuthenticationException) return 401;
        if (e instanceof ForbiddenException) return 403;
        if (e instanceof ServiceBusyException || e instanceof ServiceUnavailableException) return 503;
        return 422;
    }

    private static String code(BusinessException e) {
        if (e instanceof NotFoundException) return "NOT_FOUND";
        if (e instanceof UniquenessException) return "UNIQUENESS";
        if (e instanceof ConflictException) return "CONFLICT";
        if (e instanceof DataIntegrityException) return "DATA_INTEGRITY";
        if (e instanceof AuthenticationException) return "UNAUTHORIZED";
        if (e instanceof ForbiddenException) return "FORBIDDEN";
        if (e instanceof ServiceBusyException) return "BUSY";
        if (e instanceof ServiceUnavailableException) return "UNAVAILABLE";
        return "VALIDATION";
    }
}
