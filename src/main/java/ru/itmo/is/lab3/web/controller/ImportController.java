package ru.itmo.is.lab3.web.controller;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import org.primefaces.event.FileUploadEvent;
import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;
import org.primefaces.model.file.UploadedFile;
import ru.itmo.is.lab3.config.AppSettings;
import ru.itmo.is.lab3.dto.ImportResultDto;
import ru.itmo.is.lab3.dto.StoredFileDto;
import ru.itmo.is.lab3.security.UserSession;
import ru.itmo.is.lab3.service.ImportHistoryService;
import ru.itmo.is.lab3.service.ImportService;
import ru.itmo.is.lab3.web.message.FacesMessages;
import ru.itmo.is.lab3.web.model.ImportHistoryLazyModel;

import java.io.ByteArrayInputStream;
import java.io.Serializable;

@Named("importController")
@ViewScoped
public class ImportController implements Serializable {

    @Inject
    private ImportService importService;

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private UserSession userSession;

    @Inject
    private AppSettings settings;

    private ImportHistoryLazyModel history;
    private ImportResultDto lastResult;
    private String lastFileName;

    @PostConstruct
    public void init() {
        history = new ImportHistoryLazyModel(historyService, userSession.getUsername());
    }

    public void upload(FileUploadEvent event) {
        UploadedFile file = event.getFile();
        lastFileName = file.getFileName();
        lastResult = importService.importFile(file.getFileName(), file.getContent(), userSession.getUsername());
        if (lastResult.isSuccess()) {
            FacesMessages.info("Импорт #" + lastResult.operationId() + " выполнен: добавлено объектов "
                    + lastResult.addedCount());
        } else {
            FacesMessages.error("Импорт #" + lastResult.operationId() + " отклонён, ни один объект не создан. "
                    + "Ошибок: " + lastResult.errors().size());
        }
    }

    public StreamedContent download(long operationId) {
        StoredFileDto file = importService.downloadFile(operationId, userSession.getUsername());
        byte[] content = file.content();
        return DefaultStreamedContent.builder()
                .name(file.fileName())
                .contentType("application/json")
                .contentLength(content.length)
                .stream(() -> new ByteArrayInputStream(content))
                .build();
    }

    public ImportHistoryLazyModel getHistory() {
        return history;
    }

    public ImportResultDto getLastResult() {
        return lastResult;
    }

    public String getLastFileName() {
        return lastFileName;
    }

    public long getMaxBytes() {
        return settings.importMaxBytes();
    }
}
