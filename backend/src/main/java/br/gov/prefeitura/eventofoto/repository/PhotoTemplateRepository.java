package br.gov.prefeitura.eventofoto.repository;

import br.gov.prefeitura.eventofoto.domain.PhotoTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PhotoTemplateRepository extends JpaRepository<PhotoTemplate, UUID> {
    Optional<PhotoTemplate> findFirstByActiveTrue();
    List<PhotoTemplate> findAllByOrderByCreatedAtDesc();
}
