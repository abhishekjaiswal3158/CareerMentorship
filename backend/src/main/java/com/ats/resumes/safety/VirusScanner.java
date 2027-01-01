package com.ats.resumes.safety;

/** Looks for viruses in an uploaded file. Which one is used is a setting: app.file-scan.provider */
public interface VirusScanner {

    /** @return true when the file is clean, false when a virus was found */
    boolean isClean(byte[] file) throws ScanFailedException;

    /** The scanner could not give an answer, so nobody knows if the file is safe. */
    class ScanFailedException extends Exception {
        public ScanFailedException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
