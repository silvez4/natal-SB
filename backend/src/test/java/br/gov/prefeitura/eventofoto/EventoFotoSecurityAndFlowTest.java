package br.gov.prefeitura.eventofoto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class EventoFotoSecurityAndFlowTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(
                java.util.Map.of("email", email, "password", password)
        );
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    private byte[] createDummyJpeg() throws Exception {
        BufferedImage img = new BufferedImage(400, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, 400, 400);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "jpg", baos);
        return baos.toByteArray();
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/templates/active"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/reports/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffCanCaptureAndSendWhatsappButCannotAccessAdminEndpoints() throws Exception {
        String staffToken = loginAndGetToken("funcionario@prefeitura.gov.br", "Evento@123456");

        mockMvc.perform(get("/api/admin/reports/summary")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        MockMultipartFile photoFile = new MockMultipartFile(
                "photo", "cidadao.jpg", "image/jpeg", createDummyJpeg()
        );

        MvcResult createRes = mockMvc.perform(multipart("/api/records")
                        .file(photoFile)
                        .param("citizenName", "Maria da Silva")
                        .param("citizenWhatsapp", "(74) 99999-1234")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citizenName").value("Maria da Silva"))
                .andExpect(jsonPath("$.citizenWhatsapp").value("5574999991234"))
                .andReturn();

        String recordId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(post("/api/records/" + recordId + "/send-whatsapp")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.citizenWhatsappStatus").value("SIMULATED"));

        String adminToken = loginAndGetToken("admin@prefeitura.gov.br", "Admin@123456");
        mockMvc.perform(get("/api/admin/reports/summary")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPhotos").isNumber());
    }
}
