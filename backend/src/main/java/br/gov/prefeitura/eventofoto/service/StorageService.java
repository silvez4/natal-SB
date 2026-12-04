package br.gov.prefeitura.eventofoto.service;

import java.io.IOException;

public interface StorageService {
    String save(String folder, String filename, byte[] data) throws IOException;
    byte[] load(String storageKey) throws IOException;
    void delete(String storageKey);
}
