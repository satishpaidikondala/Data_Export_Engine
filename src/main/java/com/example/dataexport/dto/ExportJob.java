package com.example.dataexport.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ExportJob {
    private String exportId;
    private String status; // pending, processing, completed, failed
    private ExportRequest request;
    // We might need to store temp file path if we were doing async processing to file, 
    // but the requirement implies streaming on download. 
    // For "POST /exports", we return an ID. "GET /download" streams it.
    // So we just need to store the *request configuration* to use it later during the download stream.
}
