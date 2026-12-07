package ru.itmo.is.lab3.security;

import jakarta.inject.Inject;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Set;

@WebFilter(urlPatterns = "/*")
public class AuthFilter extends HttpFilter {

    private static final Set<String> PUBLIC_PATHS = Set.of("/login.xhtml", "/register.xhtml",
            "/api/auth/login", "/api/auth/register");
    private static final Set<String> ADMIN_PATHS = Set.of("/users.xhtml", "/system.xhtml");

    @Inject
    private UserSession userSession;

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getRequestURI().substring(req.getContextPath().length());

        if (isPublic(path)) {
            chain.doFilter(req, res);
            return;
        }
        if (!userSession.isLoggedIn()) {
            deny(req, res, path, HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        if ((ADMIN_PATHS.contains(path) || path.startsWith("/api/system")) && !userSession.isAdmin()) {
            deny(req, res, path, HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(req, res);
    }

    private static void deny(HttpServletRequest req, HttpServletResponse res, String path, int status)
            throws IOException {
        boolean unauthorized = status == HttpServletResponse.SC_UNAUTHORIZED;
        if (path.startsWith("/api/")) {
            res.setStatus(status);
            res.setContentType("application/json");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().printf("{\"error\":\"%s\",\"messages\":[\"%s\"]}",
                    unauthorized ? "UNAUTHORIZED" : "FORBIDDEN",
                    unauthorized ? "Требуется вход: POST /api/auth/login" : "Недостаточно прав");
            return;
        }
        if (path.startsWith("/jakarta.faces.push/")) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String target = req.getContextPath() + (unauthorized ? "/login.xhtml" : "/index.xhtml");
        if ("partial/ajax".equals(req.getHeader("Faces-Request"))) {
            res.setContentType("text/xml");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().printf("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                    + "<partial-response><redirect url=\"%s\"></redirect></partial-response>", target);
            return;
        }
        res.sendRedirect(target);
    }

    private static boolean isPublic(String path) {
        return PUBLIC_PATHS.contains(path)
                || path.startsWith("/jakarta.faces.resource/")
                || path.startsWith("/resources/");
    }
}
