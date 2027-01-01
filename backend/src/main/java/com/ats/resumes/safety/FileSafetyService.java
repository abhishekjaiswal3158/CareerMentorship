package com.ats.resumes.safety;

import com.ats.common.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSObjectKey;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Stops dangerous uploads before we read or save them: viruses, and files that can run something. */
@Service
@RequiredArgsConstructor
@Slf4j
public class FileSafetyService {

    private static final long MAX_UNPACKED = 100L * 1024 * 1024;
    private static final int MAX_PARTS = 5_000;
    private static final Set<COSName> PDF_ACTIONS =
        Set.of(COSName.getPDFName("JavaScript"), COSName.getPDFName("Launch"));
    private static final List<String> RUNS_CODE =
        List.of("vbaproject.bin", "vbadata.xml", "/activex/", ".exe", ".dll", ".js", ".vbs", ".bat", ".ps1", ".scr");

    /** Empty when no scanner is turned on in the settings. */
    private final ObjectProvider<VirusScanner> scanner;

    public void check(byte[] file, String name) {
        scan(file);
        boolean active;
        try {
            active = name.toLowerCase(Locale.ROOT).endsWith(".pdf") ? pdfRunsSomething(file) : docxRunsSomething(file);
        } catch (IOException ex) {
            // Broken or locked file: the reader that comes next explains the problem to the visitor
            return;
        } catch (RuntimeException ex) {
            // We could not finish looking, so we do not trust the file
            log.warn("Refused an upload that could not be checked: {}", ex.toString());
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "We could not read this file. Please save your resume as a new PDF and upload it again.");
        }
        if (active) {
            log.warn("Refused an upload with active content");
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "This file has macros, scripts or attached files inside. Please save your resume as a simple PDF and upload it again.");
        }
    }

    private void scan(byte[] file) {
        VirusScanner active = scanner.getIfAvailable();
        if (active == null) {
            return;
        }
        boolean clean;
        try {
            clean = active.isClean(file);
        } catch (VirusScanner.ScanFailedException ex) {
            // Unknown is not safe, so the file is not accepted
            log.error("Virus scan failed: {}", ex.getMessage(), ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                "We could not check your file for viruses right now. Please try again in a few minutes.");
        }
        if (!clean) {
            log.warn("Refused an upload: a virus was found");
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "Our virus check found a problem in this file, so we did not save it. Please scan your computer and upload a clean copy.");
        }
    }

    private static boolean pdfRunsSomething(byte[] file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file)) {
            for (COSObjectKey key : List.copyOf(document.getDocument().getXrefTable().keySet())) {
                COSBase part = document.getDocument().getObjectFromPool(key).getObject();
                if (isActive(part, 0)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static boolean isActive(COSBase part, int depth) {
        if (depth > 8) {
            return false;
        }
        if (part instanceof COSArray list) {
            for (COSBase value : list) {
                if (isActive(value, depth + 1)) {
                    return true;
                }
            }
            return false;
        }
        if (!(part instanceof COSDictionary dictionary)) {
            return false;
        }
        COSName kind = dictionary.getCOSName(COSName.S);
        if (kind != null && PDF_ACTIONS.contains(kind) || dictionary.containsKey(COSName.JS)
                || dictionary.containsKey(COSName.getPDFName("EmbeddedFiles"))) {
            return true;
        }
        // An action can also sit directly inside a page or a link
        for (COSBase value : dictionary.getValues()) {
            if (isActive(value, depth + 1)) {
                return true;
            }
        }
        return false;
    }

    /** A DOCX is a zip file. Also refuses a small file that unpacks into a huge one. */
    private static boolean docxRunsSomething(byte[] file) throws IOException {
        long unpacked = 0;
        int parts = 0;
        byte[] buffer = new byte[16 * 1024];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String part = "/" + entry.getName().toLowerCase(Locale.ROOT);
                if (++parts > MAX_PARTS || RUNS_CODE.stream().anyMatch(bad -> bad.startsWith("/") ? part.contains(bad) : part.endsWith(bad))
                        || part.contains("/embeddings/") && part.endsWith(".bin")) {
                    return true;
                }
                for (int read = zip.read(buffer); read > 0; read = zip.read(buffer)) {
                    unpacked += read;
                    if (unpacked > MAX_UNPACKED) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
