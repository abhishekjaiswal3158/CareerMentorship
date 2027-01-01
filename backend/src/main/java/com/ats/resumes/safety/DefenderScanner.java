package com.ats.resumes.safety;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Uses the Microsoft Defender that is already part of Windows. The file stays on this computer. */
@Component
@ConditionalOnProperty(name = "app.file-scan.provider", havingValue = "DEFENDER")
public class DefenderScanner implements VirusScanner {

    private static final int SECONDS = 30;

    private final String program;

    public DefenderScanner(@Value("${app.file-scan.defender-path}") String program) {
        if (!Files.isRegularFile(Path.of(program))) {
            throw new IllegalStateException("Microsoft Defender was not found at " + program);
        }
        this.program = program;
    }

    @Override
    public boolean isClean(byte[] content) throws ScanFailedException {
        Path file = null;
        Path answer = null;
        try {
            file = Files.createTempFile("upload-", ".scan");
            answer = Files.createTempFile("upload-", ".txt");
            Files.write(file, content);
            Process scan = new ProcessBuilder(
                List.of(program, "-Scan", "-ScanType", "3", "-File", file.toString(), "-DisableRemediation"))
                .redirectErrorStream(true).redirectOutput(answer.toFile()).start();
            if (!scan.waitFor(SECONDS, TimeUnit.SECONDS)) {
                scan.destroyForcibly();
                throw new ScanFailedException("The scan took too long", null);
            }
            if (scan.exitValue() == 0) {
                return true;
            }
            // Defender's always-on guard can take a bad file away before we scan it
            if (!Files.isReadable(file)) {
                return false;
            }
            String text = Files.readString(answer, StandardCharsets.ISO_8859_1);
            // It gives the same exit code for a virus and for its own errors, but errors carry an "hr" number
            if (scan.exitValue() == 2 && !text.contains("hr = ")) {
                return false;
            }
            throw new ScanFailedException("Defender ended with " + scan.exitValue(), null);
        } catch (IOException ex) {
            // 225 and 226: Windows itself blocked the file because it holds a virus
            String reason = String.valueOf(ex.getMessage());
            if (reason.contains("virus") || reason.contains("error=225") || reason.contains("error=226")) {
                return false;
            }
            throw new ScanFailedException("The scan could not run", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ScanFailedException("The scan was stopped", ex);
        } finally {
            delete(file);
            delete(answer);
        }
    }

    private static void delete(Path file) {
        try {
            if (file != null) {
                Files.deleteIfExists(file);
            }
        } catch (IOException ex) {
            file.toFile().deleteOnExit();
        }
    }
}
