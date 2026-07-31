package com.ats.platform.ai.impl;

import com.ats.platform.common.exception.BadRequestException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

@Component
public class ResumeTextExtractor {

    public String extract(byte[] fileBytes, String fileExtension) {
        String extension = fileExtension.toLowerCase(Locale.ROOT);
        try {
            return switch (extension) {
                case "pdf" -> extractPdf(fileBytes);
                case "docx" -> extractDocx(fileBytes);
                case "doc" -> extractDoc(fileBytes);
                default -> throw new BadRequestException("Unsupported resume format for parsing: " + extension);
            };
        } catch (IOException e) {
            throw new BadRequestException("Could not read resume file — it may be corrupted");
        }
    }

    private String extractPdf(byte[] fileBytes) throws IOException {
        try (var document = Loader.loadPDF(fileBytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String extractDocx(byte[] fileBytes) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(fileBytes));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }

    private String extractDoc(byte[] fileBytes) throws IOException {
        try (HWPFDocument document = new HWPFDocument(new ByteArrayInputStream(fileBytes));
             WordExtractor extractor = new WordExtractor(document)) {
            return extractor.getText();
        }
    }
}
