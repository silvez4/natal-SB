package br.gov.prefeitura.eventofoto.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "citizen_photo_records", indexes = {
    @Index(name = "idx_records_created_at", columnList = "createdAt"),
    @Index(name = "idx_records_created_by", columnList = "created_by_id")
})
public class CitizenPhotoRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String citizenName;

    @Column(nullable = false, length = 25)
    private String citizenWhatsapp;

    @Column(nullable = false, length = 255)
    private String finalPhotoStorageKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private PhotoTemplate template;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private AppUser createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WhatsAppStatus citizenWhatsappStatus = WhatsAppStatus.NOT_SENT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WhatsAppStatus prefeituraWhatsappStatus = WhatsAppStatus.NOT_SENT;

    @Column(length = 500)
    private String whatsappErrorMessage;

    private Instant whatsappSentAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public String getCitizenName() {
        return citizenName;
    }

    public void setCitizenName(String citizenName) {
        this.citizenName = citizenName;
    }

    public String getCitizenWhatsapp() {
        return citizenWhatsapp;
    }

    public void setCitizenWhatsapp(String citizenWhatsapp) {
        this.citizenWhatsapp = citizenWhatsapp;
    }

    public String getFinalPhotoStorageKey() {
        return finalPhotoStorageKey;
    }

    public void setFinalPhotoStorageKey(String finalPhotoStorageKey) {
        this.finalPhotoStorageKey = finalPhotoStorageKey;
    }

    public PhotoTemplate getTemplate() {
        return template;
    }

    public void setTemplate(PhotoTemplate template) {
        this.template = template;
    }

    public AppUser getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(AppUser createdBy) {
        this.createdBy = createdBy;
    }

    public WhatsAppStatus getCitizenWhatsappStatus() {
        return citizenWhatsappStatus;
    }

    public void setCitizenWhatsappStatus(WhatsAppStatus citizenWhatsappStatus) {
        this.citizenWhatsappStatus = citizenWhatsappStatus;
    }

    public WhatsAppStatus getPrefeituraWhatsappStatus() {
        return prefeituraWhatsappStatus;
    }

    public void setPrefeituraWhatsappStatus(WhatsAppStatus prefeituraWhatsappStatus) {
        this.prefeituraWhatsappStatus = prefeituraWhatsappStatus;
    }

    public String getWhatsappErrorMessage() {
        return whatsappErrorMessage;
    }

    public void setWhatsappErrorMessage(String whatsappErrorMessage) {
        this.whatsappErrorMessage = whatsappErrorMessage;
    }

    public Instant getWhatsappSentAt() {
        return whatsappSentAt;
    }

    public void setWhatsappSentAt(Instant whatsappSentAt) {
        this.whatsappSentAt = whatsappSentAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
