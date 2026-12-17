package com.billbuster.integration.ocr;

import com.billbuster.integration.BillExtractor;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * MEMBER 3 (OCR & Bill Scanning): reads an uploaded bill.
 *
 * 1. Digital PDF (downloaded from BESCOM/BWSSB): its text is read directly, no OCR needed.
 * 2. Scanned PDF or photo (JPG/PNG): Tesseract OCR (through Tess4J) turns the picture into text.
 * 3. BillTextParser finds the units, amount, dates and consumer number in that text.
 *
 * If Tesseract is not set up (no tessdata folder), photos simply come back empty and the user fills the
 * form by hand, so the app never breaks because of OCR.
 */
@Component
@Primary
public class TesseractBillExtractor implements BillExtractor {

    private static final Logger log = LoggerFactory.getLogger(TesseractBillExtractor.class);
    /** A digital PDF has at least this many letters of real text. */
    private static final int MIN_PDF_TEXT = 40;

    private final String tessdataPath;
    private final String language;

    public TesseractBillExtractor(@Value("${billbuster.ocr.tessdata-path:tessdata}") String tessdataPath,
                                  @Value("${billbuster.ocr.language:eng}") String language) {
        this.tessdataPath = tessdataPath;
        this.language = language;
    }

    @Override
    public ExtractedBill extract(Path billFile) throws Exception {
        String text = readText(billFile);
        log.debug("Text read from {}:\n{}", billFile.getFileName(), text);
        return BillTextParser.parse(text);
    }

    /** The bill's text, from the PDF itself or from OCR. Public so it can be shown for debugging. */
    public String readText(Path file) throws Exception {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf")) {
            try (PDDocument pdf = Loader.loadPDF(file.toFile())) {
                String text = new PDFTextStripper().getText(pdf);
                if (text != null && text.replaceAll("\\s", "").length() >= MIN_PDF_TEXT) {
                    return text;                         // digital PDF: no OCR needed
                }
                // Scanned PDF: OCR the first page (bills are one page)
                BufferedImage page = new PDFRenderer(pdf).renderImageWithDPI(0, 300, ImageType.GRAY);
                return ocr(page);
            }
        }
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) throw new IllegalArgumentException("Not a readable image: " + name);
        return ocr(image);
    }

    private String ocr(BufferedImage image) throws Exception {
        Path data = Path.of(tessdataPath);
        if (!Files.exists(data.resolve(language + ".traineddata"))) {
            log.warn("OCR skipped: {} not found. See README, 'Set up OCR'.", data.resolve(language + ".traineddata").toAbsolutePath());
            return "";
        }
        try {
            ITesseract tesseract = new Tesseract();      // not thread-safe, so one per bill
            tesseract.setDatapath(data.toAbsolutePath().toString());
            tesseract.setLanguage(language);
            tesseract.setPageSegMode(6);                  // treat the bill as one block of text
            return tesseract.doOCR(image);
        } catch (UnsatisfiedLinkError | NoClassDefFoundError e) {
            // The Tesseract program itself is missing on this computer/server
            log.warn("OCR skipped: Tesseract library not available ({})", e.getMessage());
            return "";
        }
    }
}
