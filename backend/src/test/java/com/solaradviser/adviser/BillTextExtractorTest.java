package com.solaradviser.adviser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.solaradviser.config.AppProperties;

/**
 * Reads a made-up bill photo with OCR. Skipped when tessdata/eng.traineddata is not downloaded (see README).
 */
class BillTextExtractorTest {

    @Test
    void readsABillPhoto() throws Exception {
        assumeTrue(Files.isRegularFile(Path.of("tessdata", "eng.traineddata")), "OCR language data not installed");
        BillTextExtractor extractor = new BillTextExtractor(
                new AppProperties(null, null, null, null, null, new AppProperties.Ocr("tessdata")));

        BufferedImage image = new BufferedImage(1240, 700, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(250, 248, 240));
        g.fillRect(0, 0, 1240, 700);
        g.rotate(Math.toRadians(2), 620, 350); // a slightly tilted photo
        g.setColor(new Color(30, 30, 40));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 34));
        String[] lines = {"TEST BILL (made up)", "Connected Load : 3.8 kW", "Bill Period : 08/03/2026 to 07/05/2026",
                "Units Consumed : 296", "Net Payable : Rs. 2,105.00"};
        for (int i = 0; i < lines.length; i++) {
            g.drawString(lines[i], 60, 90 + i * 70);
        }
        g.dispose();
        ByteArrayOutputStream jpg = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", jpg);

        BillTextExtractor.Extracted extracted = extractor.extract(jpg.toByteArray());
        BillFields f = BillParser.parse(extracted.text()).fields();

        assertEquals("photo-ocr", extracted.method());
        assertEquals(296, f.units());
        assertEquals(60, f.days());
        assertEquals(2105.0, f.amount());
        assertEquals(3.8, f.connectedLoadKw());
    }
}
