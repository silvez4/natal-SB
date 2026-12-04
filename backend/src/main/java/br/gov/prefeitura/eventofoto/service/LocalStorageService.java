package br.gov.prefeitura.eventofoto.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path baseDir;

    public LocalStorageService(@Value("${app.storage.base-dir}") String baseDirPath) throws IOException {
        this.baseDir = Paths.get(baseDirPath).toAbsolutePath().normalize();
        Files.createDirectories(this.baseDir);
    }

    @Override
    public String save(String folder, String filename, byte[] data) throws IOException {
        String safeFolder = sanitizeSegment(folder);
        String safeFilename = sanitizeSegment(filename);
        Path targetDir = baseDir.resolve(safeFolder).normalize();
        if (!targetDir.startsWith(baseDir)) {
            throw new SecurityException("Caminho de armazenamento inválido.");
        }
        Files.createDirectories(targetDir);

        Path targetFile = targetDir.resolve(safeFilename).normalize();
        if (!targetFile.startsWith(targetDir)) {
            throw new SecurityException("Nome de arquivo inválido.");
        }
        Files.write(targetFile, data);
        return safeFolder + "/" + safeFilename;
    }

    @Override
    public byte[] load(String storageKey) throws IOException {
        if (storageKey == null || storageKey.contains("..") || storageKey.startsWith("/")) {
            throw new SecurityException("Chave de armazenamento inválida.");
        }
        Path targetFile = baseDir.resolve(storageKey).normalize();
        if (!targetFile.startsWith(baseDir) || !Files.exists(targetFile)) {
            throw new IOException("Arquivo não encontrado.");
        }
        return Files.readAllBytes(targetFile);
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.contains("..") || storageKey.startsWith("/")) {
            return;
        }
        try {
            Path targetFile = baseDir.resolve(storageKey).normalize();
            if (targetFile.startsWith(baseDir)) {
                Files.deleteIfExists(targetFile);
            }
        } catch (IOException ignored) {
        }
    }

    private String sanitizeSegment(String segment) {
        if (segment == null || segment.isBlank() || segment.contains("..") || segment.contains("/") || segment.contains("\\")) {
            throw new SecurityException("Segmento de caminho inválido.");
        }
        return segment.trim();
    }
}
