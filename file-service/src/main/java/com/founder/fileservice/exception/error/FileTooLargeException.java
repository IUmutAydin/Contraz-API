package com.founder.fileservice.exception.error;

public class FileTooLargeException extends RuntimeException {

    private final long maxSize;
    private final long actualSize;

    public FileTooLargeException(long maxSize, long actualSize) {
        super("File size " + formatBytes(actualSize) + " exceeds the maximum allowed size of " + formatBytes(maxSize));
        this.maxSize = maxSize;
        this.actualSize = actualSize;
    }

    public long getMaxSize() {
        return maxSize;
    }

    public long getActualSize() {
        return actualSize;
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
    }
}
