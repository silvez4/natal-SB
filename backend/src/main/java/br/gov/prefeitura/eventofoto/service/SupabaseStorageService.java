package br.gov.prefeitura.eventofoto.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "supabase")
public class SupabaseStorageService implements StorageService {

    private final RestClient restClient;
    private final String serviceKey;
    private final String bucket;

    public SupabaseStorageService(
            @Value("${app.storage.supabase.url}") String supabaseUrl,
            @Value("${app.storage.supabase.service-key}") String serviceKey,
            @Value("${app.storage.supabase.bucket}") String bucket
    ) {
        if (supabaseUrl == null || supabaseUrl.isBlank() || serviceKey == null || serviceKey.isBlank()) {
            throw new IllegalStateException("SUPABASE_URL e SUPABASE_SERVICE_KEY são obrigatórios quando STORAGE_PROVIDER=supabase.");
        }
        String cleanUrl = supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
        this.restClient = RestClient.builder().baseUrl(cleanUrl).build();
        this.serviceKey = serviceKey.trim();
        this.bucket = bucket.trim();
    }

    @Override
    public String save(String folder, String filename, byte[] data) throws IOException {
        String safeFolder = sanitizeSegment(folder);
        String safeFilename = sanitizeSegment(filename);
        String objectPath = safeFolder + "/" + safeFilename;

        MediaType contentType = safeFilename.toLowerCase().endsWith(".png")
                ? MediaType.IMAGE_PNG
                : MediaType.IMAGE_JPEG;

        try {
            var req = restClient.post()
                    .uri("/storage/v1/object/{bucket}/{folder}/{file}", bucket, safeFolder, safeFilename)
                    .header("apikey", serviceKey)
                    .header("x-upsert", "true")
                    .contentType(contentType);
            if (!serviceKey.startsWith("sb_secret_")) {
                req = req.header("Authorization", "Bearer " + serviceKey);
            }
            req.body(data)
                    .retrieve()
                    .toBodilessEntity();
            return objectPath;
        } catch (Exception ex) {
            throw new IOException("Erro ao salvar arquivo no Supabase Storage: " + ex.getMessage(), ex);
        }
    }

    @Override
    public byte[] load(String storageKey) throws IOException {
        if (storageKey == null || storageKey.contains("..") || storageKey.startsWith("/")) {
            throw new SecurityException("Chave de armazenamento inválida.");
        }
        String[] parts = storageKey.split("/", 2);
        if (parts.length != 2) {
            throw new IOException("Chave de armazenamento malformada.");
        }
        try {
            var req = restClient.get()
                    .uri("/storage/v1/object/{bucket}/{folder}/{file}", bucket, parts[0], parts[1])
                    .header("apikey", serviceKey);
            if (!serviceKey.startsWith("sb_secret_")) {
                req = req.header("Authorization", "Bearer " + serviceKey);
            }
            byte[] bytes = req.retrieve()
                    .body(byte[].class);
            if (bytes == null) {
                throw new IOException("Arquivo vazio ou não encontrado no Supabase Storage.");
            }
            return bytes;
        } catch (Exception ex) {
            throw new IOException("Erro ao carregar arquivo do Supabase Storage: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.contains("..") || storageKey.startsWith("/")) {
            return;
        }
        String[] parts = storageKey.split("/", 2);
        if (parts.length != 2) {
            return;
        }
        try {
            var req = restClient.delete()
                    .uri("/storage/v1/object/{bucket}/{folder}/{file}", bucket, parts[0], parts[1])
                    .header("apikey", serviceKey);
            if (!serviceKey.startsWith("sb_secret_")) {
                req = req.header("Authorization", "Bearer " + serviceKey);
            }
            req.retrieve().toBodilessEntity();
        } catch (Exception ignored) {
            // Ignore missing file on storage when cleaning up old records
        }
    }

    private String sanitizeSegment(String segment) {
        if (segment == null || segment.isBlank() || segment.contains("..") || segment.contains("/") || segment.contains("\\")) {
            throw new SecurityException("Segmento de caminho inválido.");
        }
        return segment.trim();
    }
}
