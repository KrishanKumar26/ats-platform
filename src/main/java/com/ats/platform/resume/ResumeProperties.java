package com.ats.platform.resume;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.resume")
public record ResumeProperties(String storagePath, List<String> allowedExtensions, long maxSizeMb) {
}
