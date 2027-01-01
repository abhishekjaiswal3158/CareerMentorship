package com.ats.resumes.safety;

import com.ats.common.exception.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionJavaScript;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionLaunch;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FileSafetyServiceTest {

    private static final String DEFENDER = "C:/Program Files/Windows Defender/MpCmdRun.exe";

    private interface PdfChange {
        void apply(PDDocument document, PDPage page) throws Exception;
    }

    @Test
    void ordinaryResumesPass() throws Exception {
        FileSafetyService service = service(null);
        service.check(pdf((document, page) -> {
            PDActionURI web = new PDActionURI();
            web.setURI("https://github.com/someone");
            link(page).setAction(web);
        }), "cv.pdf");
        service.check(docx("word/document.xml", "word/embeddings/Microsoft_Excel_Sheet.xlsx"), "cv.docx");
        service.check("%PDF broken".getBytes(StandardCharsets.US_ASCII), "broken.pdf");
    }

    @Test
    void pdfThatCanRunSomethingIsRefused() throws Exception {
        assertRefused(400, null, pdf((d, page) -> d.getDocumentCatalog().setOpenAction(new PDActionJavaScript("app.alert(1)"))), "a.pdf");
        assertRefused(400, null, pdf((d, page) -> link(page).setAction(new PDActionLaunch())), "b.PDF");
        assertRefused(400, null, pdf((d, page) -> {
            PDDocumentNameDictionary names = new PDDocumentNameDictionary(d.getDocumentCatalog());
            PDEmbeddedFilesNameTreeNode files = new PDEmbeddedFilesNameTreeNode();
            files.setNames(Map.of());
            names.setEmbeddedFiles(files);
            d.getDocumentCatalog().setNames(names);
        }), "c.pdf");
    }

    @Test
    void docxWithMacrosProgramsOrAZipBombIsRefused() throws Exception {
        for (String part : List.of("word/vbaProject.bin", "word/embeddings/oleObject1.bin", "word/activeX/activeX1.xml", "word/run.exe")) {
            assertRefused(400, null, docx("word/document.xml", part), "cv.docx");
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            byte[] zeros = new byte[1024 * 1024];
            for (int i = 0; i < 101; i++) {
                zip.write(zeros);
            }
        }
        assertRefused(400, null, bytes.toByteArray(), "bomb.docx");
    }

    @Test
    void virusIsRefusedAndAnUnknownResultIsNotTreatedAsSafe() throws Exception {
        byte[] file = docx("word/document.xml");
        assertRefused(400, content -> false, file, "cv.docx");
        assertRefused(503, content -> {
            throw new VirusScanner.ScanFailedException("down", null);
        }, file, "cv.docx");
        service(content -> true).check(file, "cv.docx");
    }

    @Test
    void clamAvGetsTheWholeFileAndItsAnswersAreUnderstood() throws Exception {
        byte[] file = new byte[150_000];
        file[149_999] = 7;
        assertTrue(clamAv(file, "stream: OK\0"));
        assertFalse(clamAv(file, "stream: Eicar-Test-Signature FOUND\0"));
        assertThrows(VirusScanner.ScanFailedException.class, () -> clamAv(file, "INSTREAM size limit exceeded. ERROR\0"));
        assertThrows(VirusScanner.ScanFailedException.class, () -> new ClamAvScanner("127.0.0.1", 1).isClean(file));
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void defenderPassesACleanFileAndLeavesNothingBehind() throws Exception {
        assumeTrue(Files.isRegularFile(Path.of(DEFENDER)));
        long before = leftovers();
        assertTrue(new DefenderScanner(DEFENDER).isClean(docx("word/document.xml")));
        assertEquals(before, leftovers());
        assertThrows(IllegalStateException.class, () -> new DefenderScanner("C:/nowhere/none.exe"));
    }

    private static long leftovers() throws Exception {
        try (var files = Files.list(Path.of(System.getProperty("java.io.tmpdir")))) {
            return files.filter(file -> file.getFileName().toString().matches("upload-.*\\.(scan|txt)")).count();
        }
    }

    private static boolean clamAv(byte[] file, String answer) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            CompletableFuture<byte[]> received = CompletableFuture.supplyAsync(() -> {
                try (Socket socket = server.accept()) {
                    DataInputStream in = new DataInputStream(socket.getInputStream());
                    assertEquals("zINSTREAM\0", new String(in.readNBytes(10), StandardCharsets.US_ASCII));
                    ByteArrayOutputStream all = new ByteArrayOutputStream();
                    for (int length = in.readInt(); length > 0; length = in.readInt()) {
                        all.write(in.readNBytes(length));
                    }
                    socket.getOutputStream().write(answer.getBytes(StandardCharsets.US_ASCII));
                    return all.toByteArray();
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            });
            boolean clean = new ClamAvScanner("127.0.0.1", server.getLocalPort()).isClean(file);
            assertArrayEquals(file, received.get());
            return clean;
        }
    }

    private static void assertRefused(int status, VirusScanner scanner, byte[] file, String name) {
        ApiException error = assertThrows(ApiException.class, () -> service(scanner).check(file, name));
        assertEquals(status, error.getStatus().value());
    }

    private static FileSafetyService service(VirusScanner scanner) {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        if (scanner != null) {
            beans.registerSingleton("scanner", scanner);
        }
        ObjectProvider<VirusScanner> provider = beans.getBeanProvider(VirusScanner.class);
        return new FileSafetyService(provider);
    }

    private static PDAnnotationLink link(PDPage page) throws Exception {
        PDAnnotationLink link = new PDAnnotationLink();
        page.setAnnotations(List.of(link));
        return link;
    }

    private static byte[] pdf(PdfChange change) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            change.apply(document, page);
            document.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] docx(String... parts) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (String part : parts) {
                zip.putNextEntry(new ZipEntry(part));
                zip.write("<x/>".getBytes(StandardCharsets.US_ASCII));
            }
        }
        return bytes.toByteArray();
    }
}
