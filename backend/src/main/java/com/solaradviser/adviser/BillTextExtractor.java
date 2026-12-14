package com.solaradviser.adviser;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.solaradviser.config.AppProperties;

import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;

/**
 * Gets the text out of a bill file, with free libraries that run inside the backend:
 * - PDF with text (downloaded e-bill): PDFBox reads the text exactly.
 * - Scanned PDF, or a photo (JPG/PNG): Tesseract OCR. Needs eng.traineddata in the tessdata folder.
 * Files are only held in memory and never saved.
 */
@Component
public class BillTextExtractor {

    /** method: pdf-text, pdf-ocr or photo-ocr. */
    public record Extracted(String text, String method) {}

    /** A problem to show the customer for this file (the other files still get read). */
    public static class UnreadableFileException extends Exception {
        public UnreadableFileException(String message) {
            super(message);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(BillTextExtractor.class);

    private static final int MAX_PDF_PAGES = 10;
    private static final int MAX_OCR_PAGES = 3;
    private static final int OCR_DPI = 300;
    private static final int MIN_TEXT_CHARS = 40; // less than this from a PDF means it is a scan

    private final Path tessdata;

    public BillTextExtractor(AppProperties props) {
        String configured = props.ocr() == null ? null : props.ocr().tessdataPath();
        this.tessdata = Path.of(configured == null || configured.isBlank() ? "tessdata" : configured).toAbsolutePath();
    }

    /** True when photo reading can work (the language data file is in place). */
    public boolean ocrAvailable() {
        return Files.isRegularFile(tessdata.resolve("eng.traineddata"));
    }

    public Extracted extract(byte[] bytes) throws UnreadableFileException {
        if (isPdf(bytes)) {
            return fromPdf(bytes);
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw new UnreadableFileException("This file type is not supported. Please upload a PDF, JPG or PNG.");
        }
        return new Extracted(ocr(List.of(image)), "photo-ocr");
    }

    private Extracted fromPdf(byte[] bytes) throws UnreadableFileException {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            int pages = doc.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setEndPage(Math.min(pages, MAX_PDF_PAGES));
            String text = stripper.getText(doc);
            if (text.strip().length() >= MIN_TEXT_CHARS) {
                return new Extracted(text, "pdf-text");
            }
            // A scanned PDF: no text inside, so read the page pictures with OCR
            PDFRenderer renderer = new PDFRenderer(doc);
            List<BufferedImage> images = new ArrayList<>();
            for (int i = 0; i < Math.min(pages, MAX_OCR_PAGES); i++) {
                images.add(renderer.renderImageWithDPI(i, OCR_DPI, ImageType.GRAY));
            }
            return new Extracted(ocr(images), "pdf-ocr");
        } catch (InvalidPasswordException e) {
            throw new UnreadableFileException("This PDF has a password. Please upload a PDF without a password.");
        } catch (IOException e) {
            throw new UnreadableFileException("This PDF could not be opened. It may be damaged.");
        }
    }

    private String ocr(List<BufferedImage> images) throws UnreadableFileException {
        if (!ocrAvailable()) {
            throw new UnreadableFileException("Reading photos is not set up on this server yet. "
                    + "Please upload the PDF bill from the KSEB app or website, or type the numbers.");
        }
        Tesseract tesseract = new Tesseract(); // not thread-safe: one per request
        tesseract.setDatapath(tessdata.toString());
        tesseract.setLanguage("eng");
        StringBuilder text = new StringBuilder();
        try {
            for (BufferedImage image : images) {
                text.append(tesseract.doOCR(image)).append('\n');
            }
        } catch (TesseractException | LinkageError e) {
            log.warn("OCR failed", e);
            throw new UnreadableFileException("This photo could not be read. Please try a clearer photo, "
                    + "upload the PDF bill, or type the numbers.");
        }
        return text.toString();
    }

    private static boolean isPdf(byte[] bytes) {
        return bytes.length >= 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
    }
}
