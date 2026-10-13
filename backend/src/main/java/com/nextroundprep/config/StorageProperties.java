package com.nextroundprep.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Upload storage limits for resumes and job descriptions.
 *
 * <p>Content types are allowlisted (never denylisted) and the declared type is
 * cross-checked against the file's magic bytes before the document is parsed.
 */
@ConfigurationProperties(prefix = "nrp.storage")
public class StorageProperties {

    private String directory = "./storage";

    private int maxFileSizeMb = 5;

    private List<String> allowedContentTypes = List.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain");

    public String getDirectory() {
        return directory;
    }

    public void setDirectory(String directory) {
        this.directory = directory;
    }

    public int getMaxFileSizeMb() {
        return maxFileSizeMb;
    }

    public void setMaxFileSizeMb(int maxFileSizeMb) {
        this.maxFileSizeMb = maxFileSizeMb;
    }

    public long getMaxFileSizeBytes() {
        return (long) maxFileSizeMb * 1024L * 1024L;
    }

    public List<String> getAllowedContentTypes() {
        return allowedContentTypes;
    }

    public void setAllowedContentTypes(List<String> allowedContentTypes) {
        this.allowedContentTypes = allowedContentTypes;
    }
}
