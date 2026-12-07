package ru.itmo.is.lab3.web.controller;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import ru.itmo.is.lab3.dto.SystemStatusDto;
import ru.itmo.is.lab3.exception.ForbiddenException;
import ru.itmo.is.lab3.fault.FaultPoint;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.MonitoringService;
import ru.itmo.is.lab3.web.message.FacesMessages;

import java.io.Serializable;

@Named("systemController")
@ViewScoped
public class SystemController implements Serializable {

    @Inject
    private MonitoringService monitoring;

    @Inject
    private UserSession userSession;

    private SystemStatusDto status;
    private FaultPoint fault;

    @PostConstruct
    public void refresh() {
        requireAdmin();
        status = monitoring.status();
        fault = status.fault();
    }

    public void toggleCacheLogging() {
        requireAdmin();
        monitoring.setCacheStatisticsLogging(!status.cacheStatisticsLogging());
        refresh();
    }

    public void clearCacheStatistics() {
        requireAdmin();
        monitoring.clearCacheStatistics();
        refresh();
    }

    public void evictCache() {
        requireAdmin();
        monitoring.evictCache();
        FacesMessages.info("L2-кэш очищен: следующие чтения возьмут данные из БД");
        refresh();
    }

    public void applyFault() {
        requireAdmin();
        monitoring.setFault(fault);
        FacesMessages.info("Режим имитации сбоя: " + fault);
        refresh();
    }

    public void recoverImports() {
        requireAdmin();
        FacesMessages.info("Восстановлено незавершённых импортов: " + monitoring.recoverImports());
        refresh();
    }

    public SystemStatusDto getStatus() {
        return status;
    }

    public FaultPoint getFault() {
        return fault;
    }

    public void setFault(FaultPoint fault) {
        this.fault = fault;
    }

    public FaultPoint[] getFaultPoints() {
        return FaultPoint.values();
    }

    private void requireAdmin() {
        if (!userSession.isAdmin()) {
            throw new ForbiddenException("Страница доступна только администратору");
        }
    }
}
