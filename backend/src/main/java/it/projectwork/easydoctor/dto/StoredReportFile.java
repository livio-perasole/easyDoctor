package it.projectwork.easydoctor.dto;

import org.springframework.core.io.Resource;

public record StoredReportFile(Resource resource, String filename, String contentType, long size) {
}
