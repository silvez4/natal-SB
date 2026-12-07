package br.gov.prefeitura.eventofoto.service;

import br.gov.prefeitura.eventofoto.domain.WhatsAppStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@Service
public class WhatsAppService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);

    private final boolean enabled;
    private final String apiVersion;
    private final String phoneNumberId;
    private final String accessToken;
    private final String prefeituraCopyNumber;
    private final String defaultCaption;
    private final String templateName;
    private final String templateLang;
    private final RestClient restClient;

    public WhatsAppService(
            @Value("${app.whatsapp.enabled}") boolean enabled,
            @Value("${app.whatsapp.api-version}") String apiVersion,
            @Value("${app.whatsapp.phone-number-id}") String phoneNumberId,
            @Value("${app.whatsapp.access-token}") String accessToken,
            @Value("${app.whatsapp.prefeitura-copy-number}") String prefeituraCopyNumber,
            @Value("${app.whatsapp.default-caption}") String defaultCaption,
            @Value("${app.whatsapp.template-name:}") String templateName,
            @Value("${app.whatsapp.template-lang:pt_BR}") String templateLang
    ) {
        this.enabled = enabled;
        this.apiVersion = apiVersion;
        this.phoneNumberId = phoneNumberId;
        this.accessToken = accessToken;
        this.prefeituraCopyNumber = prefeituraCopyNumber;
        this.defaultCaption = defaultCaption;
        this.templateName = templateName == null ? "" : templateName.trim();
        this.templateLang = (templateLang == null || templateLang.isBlank()) ? "pt_BR" : templateLang.trim();
        this.restClient = RestClient.builder()
                .baseUrl("https://graph.facebook.com")
                .build();
    }

    public record SendResult(
            WhatsAppStatus citizenStatus,
            WhatsAppStatus prefeituraStatus,
            String errorMessage
    ) {}

    public SendResult sendPhotoToCitizenAndPrefeitura(String citizenPhone, String citizenName, byte[] jpegBytes) {
        String normalizedCitizen = normalizeBrazilPhone(citizenPhone);
        java.util.List<String> copyNumbers = java.util.Arrays.stream(
                        (prefeituraCopyNumber == null ? "" : prefeituraCopyNumber).split(","))
                .map(WhatsAppService::normalizeBrazilPhone)
                .filter(s -> !s.isBlank())
                .toList();

        if (!enabled || accessToken == null || accessToken.isBlank() || phoneNumberId == null || phoneNumberId.isBlank()) {
            log.info("[WhatsApp SIMULATED] Enviaria foto de '{}' para cidadão={} e gabinete={}",
                    citizenName, normalizedCitizen, copyNumbers);
            return new SendResult(
                    WhatsAppStatus.SIMULATED,
                    copyNumbers.isEmpty() ? WhatsAppStatus.NOT_SENT : WhatsAppStatus.SIMULATED,
                    "WhatsApp Cloud API em modo simulação (configure WHATSAPP_ENABLED=true e credenciais Meta)."
            );
        }

        try {
            String mediaId = uploadMedia(jpegBytes);

            WhatsAppStatus citizenStatus = sendImageMessage(normalizedCitizen, mediaId, defaultCaption);
            WhatsAppStatus prefeituraStatus = copyNumbers.isEmpty() ? WhatsAppStatus.NOT_SENT : WhatsAppStatus.SENT;
            for (String copyNumber : copyNumbers) {
                WhatsAppStatus st = sendImageMessage(
                        copyNumber,
                        mediaId,
                        defaultCaption + " | Cidadão: " + citizenName + " (" + normalizedCitizen + ")"
                );
                if (st == WhatsAppStatus.FAILED) {
                    prefeituraStatus = WhatsAppStatus.FAILED;
                }
            }
            return new SendResult(citizenStatus, prefeituraStatus, null);
        } catch (RestClientResponseException ex) {
            String body = ex.getResponseBodyAsString();
            log.error("Erro Meta Graph API ({}): {}", ex.getStatusCode(), body);
            String msg = (body != null && !body.isBlank()) ? body : ex.getMessage();
            return new SendResult(WhatsAppStatus.FAILED, WhatsAppStatus.FAILED, msg);
        } catch (Exception ex) {
            log.error("Erro ao enviar foto via WhatsApp Cloud API", ex);
            return new SendResult(WhatsAppStatus.FAILED, WhatsAppStatus.FAILED, ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String uploadMedia(byte[] jpegBytes) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("messaging_product", "whatsapp");
        body.add("type", "image/jpeg");

        HttpHeaders fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.IMAGE_JPEG);
        ByteArrayResource resource = new ByteArrayResource(jpegBytes) {
            @Override
            public String getFilename() {
                return "foto-evento.jpg";
            }
        };
        body.add("file", new HttpEntity<>(resource, fileHeaders));

        Map<String, Object> response = restClient.post()
                .uri("/{version}/{phoneNumberId}/media", apiVersion, phoneNumberId)
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(Map.class);

        if (response == null || !response.containsKey("id")) {
            throw new IllegalStateException("Falha ao fazer upload da mídia na Meta Graph API.");
        }
        return String.valueOf(response.get("id"));
    }

    private WhatsAppStatus sendImageMessage(String toDigits, String mediaId, String caption) {
        if (toDigits.isBlank()) {
            return WhatsAppStatus.FAILED;
        }
        Map<String, Object> payload;
        if (!templateName.isBlank()) {
            payload = Map.of(
                    "messaging_product", "whatsapp",
                    "recipient_type", "individual",
                    "to", toDigits,
                    "type", "template",
                    "template", Map.of(
                            "name", templateName,
                            "language", Map.of("code", templateLang),
                            "components", java.util.List.of(
                                    Map.of(
                                            "type", "header",
                                            "parameters", java.util.List.of(
                                                    Map.of(
                                                            "type", "image",
                                                            "image", Map.of("id", mediaId)
                                                    )
                                            )
                                    )
                            )
                    )
            );
        } else {
            payload = Map.of(
                    "messaging_product", "whatsapp",
                    "recipient_type", "individual",
                    "to", toDigits,
                    "type", "image",
                    "image", Map.of(
                            "id", mediaId,
                            "caption", caption
                    )
            );
        }

        restClient.post()
                .uri("/{version}/{phoneNumberId}/messages", apiVersion, phoneNumberId)
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();

        return WhatsAppStatus.SENT;
    }

    public static String normalizeBrazilPhone(String raw) {
        if (raw == null) {
            return "";
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isBlank()) {
            return "";
        }
        if ((digits.length() == 10 || digits.length() == 11) && !digits.startsWith("55")) {
            return "55" + digits;
        }
        return digits;
    }
}
