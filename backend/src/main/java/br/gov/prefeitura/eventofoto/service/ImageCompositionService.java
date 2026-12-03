package br.gov.prefeitura.eventofoto.service;

import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

@Service
public class ImageCompositionService {

    private static final int MAX_DIMENSION = 4096;

    public record PngValidationResult(int width, int height) {}

    public PngValidationResult validatePngTemplate(byte[] pngBytes) throws IOException {
        if (pngBytes == null || pngBytes.length < 8) {
            throw new IllegalArgumentException("Arquivo PNG inválido ou vazio.");
        }
        // Check PNG magic bytes: 89 50 4E 47 0D 0A 1A 0A
        byte[] magic = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < magic.length; i++) {
            if (pngBytes[i] != magic[i]) {
                throw new IllegalArgumentException("A moldura deve ser um arquivo PNG válido.");
            }
        }

        BufferedImage img = ImageIO.read(new ByteArrayInputStream(pngBytes));
        if (img == null) {
            throw new IllegalArgumentException("Não foi possível decodificar a imagem PNG.");
        }
        if (img.getWidth() > MAX_DIMENSION || img.getHeight() > MAX_DIMENSION || img.getWidth() < 100 || img.getHeight() < 100) {
            throw new IllegalArgumentException("Dimensões da moldura devem estar entre 100px e 4096px.");
        }
        return new PngValidationResult(img.getWidth(), img.getHeight());
    }

    public byte[] composePhotoWithTemplate(byte[] rawPhotoBytes, byte[] templatePngBytes) throws IOException {
        if (rawPhotoBytes == null || rawPhotoBytes.length == 0) {
            throw new IllegalArgumentException("Foto enviada está vazia.");
        }

        BufferedImage photo = ImageIO.read(new ByteArrayInputStream(rawPhotoBytes));
        if (photo == null) {
            throw new IllegalArgumentException("Arquivo de foto inválido. Envie JPG ou PNG válido.");
        }

        BufferedImage template = ImageIO.read(new ByteArrayInputStream(templatePngBytes));
        if (template == null) {
            throw new IllegalStateException("Moldura ativa inválida.");
        }

        int canvasW = template.getWidth();
        int canvasH = template.getHeight();

        BufferedImage output = new BufferedImage(canvasW, canvasH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = output.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, canvasW, canvasH);

            // Cover-fit scaling so the photo fills the template without distortion
            double scaleX = (double) canvasW / photo.getWidth();
            double scaleY = (double) canvasH / photo.getHeight();
            double scale = Math.max(scaleX, scaleY);

            int drawW = (int) Math.round(photo.getWidth() * scale);
            int drawH = (int) Math.round(photo.getHeight() * scale);
            int drawX = (canvasW - drawW) / 2;
            int drawY = (canvasH - drawH) / 2;

            g2d.drawImage(photo, drawX, drawY, drawW, drawH, null);

            // Overlay PNG template with transparency
            g2d.setComposite(AlphaComposite.SrcOver);
            g2d.drawImage(template, 0, 0, canvasW, canvasH, null);
        } finally {
            g2d.dispose();
        }

        return encodeJpeg(output, 0.92f);
    }

    /**
     * Generates a default PNG frame with transparent center cutout for first-run convenience.
     */
    public byte[] createDefaultFramePng() throws IOException {
        int w = 1080;
        int h = 1350;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = img.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Background wine/burgundy frame
            g2d.setColor(new Color(0x7D, 0x1E, 0x42));
            g2d.fillRect(0, 0, w, h);

            // Cut out transparent window in the center
            int marginX = 72;
            int topY = 180;
            int winW = w - (marginX * 2);
            int winH = 920;

            g2d.setComposite(AlphaComposite.Clear);
            g2d.fill(new RoundRectangle2D.Double(marginX, topY, winW, winH, 24, 24));

            // Draw gold border around cutout
            g2d.setComposite(AlphaComposite.SrcOver);
            g2d.setColor(new Color(0xD4, 0xAF, 0x37));
            g2d.setStroke(new BasicStroke(10f));
            g2d.draw(new RoundRectangle2D.Double(marginX, topY, winW, winH, 24, 24));

            // Top title
            g2d.setColor(new Color(0xF3, 0xD2, 0x7A));
            g2d.setFont(new Font("Serif", Font.BOLD, 64));
            FontMetrics fmTop = g2d.getFontMetrics();
            String topText = "Natal Encantado";
            g2d.drawString(topText, (w - fmTop.stringWidth(topText)) / 2, 118);

            // Bottom title
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 44));
            FontMetrics fmBottom = g2d.getFontMetrics();
            String bottomText = "SENHOR DO BONFIM";
            g2d.drawString(bottomText, (w - fmBottom.stringWidth(bottomText)) / 2, h - 105);
        } finally {
            g2d.dispose();
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    private byte[] encodeJpeg(BufferedImage image, float quality) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            ImageIO.write(image, "jpg", baos);
            return baos.toByteArray();
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(quality);
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return baos.toByteArray();
    }
}
