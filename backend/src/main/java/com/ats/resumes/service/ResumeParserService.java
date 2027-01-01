package com.ats.resumes.service;

import com.ats.common.exception.UnreadableResumeException;
import com.ats.resumes.safety.FileSafetyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResumeParserService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
    private static final int MIN_READABLE_TEXT_LENGTH = 50;

    private final FileSafetyService fileSafety;

    public String extractText(MultipartFile file) {
        validateFile(file);

        String filename = file.getOriginalFilename();
        if (filename == null) {
            throw new IllegalArgumentException("File name must not be empty.");
        }
        fileSafety.check(read(file), filename);

        String lowerName = filename.toLowerCase(Locale.ROOT);
        String text;

        try {
            if (lowerName.endsWith(".pdf")) {
                text = extractFromPdf(file);
            } else if (lowerName.endsWith(".docx")) {
                text = extractFromDocx(file);
            } else {
                throw new IllegalArgumentException("Unsupported file type. Please upload a PDF or DOCX file.");
            }
        } catch (UnreadableResumeException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse resume file: {}", filename, e);
            throw new IllegalArgumentException("Unable to read resume file: " + e.getMessage());
        }

        // Check if text is readable or if document was a scanned image (FR-016)
        String trimmed = text != null ? text.replaceAll("\\s+", " ").trim() : "";
        if (trimmed.length() < MIN_READABLE_TEXT_LENGTH) {
            throw new UnreadableResumeException(
                "Scanned or image-only resume detected with no extractable text. " +
                "Please upload a standard text-based PDF or DOCX file."
            );
        }

        return trimmed;
    }

    private static byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Unable to read this file. Please try again.");
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select a resume file to upload.");
        }

        // The name can lie, so check how the file really starts: %PDF for PDF, PK for DOCX
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        byte[] start = new byte[1024];
        int read;
        try (java.io.InputStream in = file.getInputStream()) {
            read = in.readNBytes(start, 0, start.length);
        } catch (java.io.IOException ex) {
            throw new IllegalArgumentException("Unable to read this file. Please try again.");
        }
        String head = new String(start, 0, read, java.nio.charset.StandardCharsets.ISO_8859_1);
        if ((name.endsWith(".pdf") && !head.contains("%PDF")) || (name.endsWith(".docx") && !head.startsWith("PK"))) {
            throw new IllegalArgumentException("This file is not a real PDF or DOCX. Please upload another file.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size exceeds 10MB limit. Current size: " + (file.getSize() / (1024 * 1024)) + "MB.");
        }

        String filename = file.getOriginalFilename();
        if (filename == null || (!filename.toLowerCase().endsWith(".pdf") && !filename.toLowerCase().endsWith(".docx"))) {
            throw new IllegalArgumentException("Invalid file format. Only PDF (.pdf) and Word (.docx) files are supported.");
        }
    }

    private String extractFromPdf(MultipartFile file) throws Exception {
        byte[] bytes = file.getBytes();
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }

    private String extractFromDocx(MultipartFile file) throws Exception {
        try (InputStream is = file.getInputStream();
             XWPFDocument document = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }
}

