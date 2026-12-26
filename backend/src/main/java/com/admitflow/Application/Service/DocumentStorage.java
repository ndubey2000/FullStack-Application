package com.admitflow.Application.Service;

import com.admitflow.Exception.GeneralException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DocumentStorage {

    private final Path folder;

    public DocumentStorage(@Value("${app.upload.folder:${user.home}/admitflow-uploads}") String folder) {
        this.folder = Path.of(folder);
    }

    public String save(byte[] content) throws GeneralException {
        String fileRef = UUID.randomUUID() + extensionOf(content);
        try {
            Files.createDirectories(folder);
            Files.write(folder.resolve(fileRef), content);
        } catch (IOException e) {
            throw new GeneralException("500:The file could not be saved. Please try again");
        }
        return fileRef;
    }

    public byte[] load(String fileRef) throws GeneralException {
        try {
            return Files.readAllBytes(folder.resolve(fileRef));
        } catch (IOException e) {
            throw new GeneralException("404:The file could not be found");
        }
    }

    // Looks at the first bytes, because a file's name and claimed type can be faked
    private String extensionOf(byte[] content) throws GeneralException {
        if (startsWith(content, 0x25, 0x50, 0x44, 0x46)) return ".pdf";
        if (startsWith(content, 0xFF, 0xD8, 0xFF)) return ".jpg";
        if (startsWith(content, 0x89, 0x50, 0x4E, 0x47)) return ".png";
        throw new GeneralException("400:Choose a PDF, JPG or PNG file");
    }

    private boolean startsWith(byte[] content, int... expected) {
        if (content.length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if ((content[i] & 0xFF) != expected[i]) return false;
        }
        return true;
    }
}