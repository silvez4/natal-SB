package br.gov.prefeitura.eventofoto.repository;

import br.gov.prefeitura.eventofoto.domain.CitizenPhotoRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface CitizenPhotoRecordRepository extends JpaRepository<CitizenPhotoRecord, UUID> {

    @Query("""
        SELECT r FROM CitizenPhotoRecord r
        JOIN FETCH r.createdBy u
        JOIN FETCH r.template t
        WHERE r.createdAt >= :startDate
          AND r.createdAt <= :endDate
          AND (LOWER(r.citizenName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR r.citizenWhatsapp LIKE CONCAT('%', :search, '%'))
        ORDER BY r.createdAt DESC
        """)
    Page<CitizenPhotoRecord> findFilteredAll(
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT r FROM CitizenPhotoRecord r
        JOIN FETCH r.createdBy u
        JOIN FETCH r.template t
        WHERE u.id = :createdById
          AND r.createdAt >= :startDate
          AND r.createdAt <= :endDate
          AND (LOWER(r.citizenName) LIKE LOWER(CONCAT('%', :search, '%'))
               OR r.citizenWhatsapp LIKE CONCAT('%', :search, '%'))
        ORDER BY r.createdAt DESC
        """)
    Page<CitizenPhotoRecord> findFilteredByUser(
            @Param("createdById") UUID createdById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT r.createdBy.id, r.createdBy.name, r.createdBy.email, COUNT(r),
               SUM(CASE WHEN r.citizenWhatsappStatus = br.gov.prefeitura.eventofoto.domain.WhatsAppStatus.SENT
                          OR r.citizenWhatsappStatus = br.gov.prefeitura.eventofoto.domain.WhatsAppStatus.SIMULATED THEN 1 ELSE 0 END)
        FROM CitizenPhotoRecord r
        WHERE r.createdAt >= :startDate
          AND r.createdAt <= :endDate
        GROUP BY r.createdBy.id, r.createdBy.name, r.createdBy.email
        ORDER BY COUNT(r) DESC
        """)
    List<Object[]> aggregateAllStaff(
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT r.createdBy.id, r.createdBy.name, r.createdBy.email, COUNT(r),
               SUM(CASE WHEN r.citizenWhatsappStatus = br.gov.prefeitura.eventofoto.domain.WhatsAppStatus.SENT
                          OR r.citizenWhatsappStatus = br.gov.prefeitura.eventofoto.domain.WhatsAppStatus.SIMULATED THEN 1 ELSE 0 END)
        FROM CitizenPhotoRecord r
        WHERE r.createdBy.id = :createdById
          AND r.createdAt >= :startDate
          AND r.createdAt <= :endDate
        GROUP BY r.createdBy.id, r.createdBy.name, r.createdBy.email
        ORDER BY COUNT(r) DESC
        """)
    List<Object[]> aggregateBySingleStaff(
            @Param("createdById") UUID createdById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    long countByCreatedAtBetween(Instant startDate, Instant endDate);

    boolean existsByTemplateId(UUID templateId);
}
