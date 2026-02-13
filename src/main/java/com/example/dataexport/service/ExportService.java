package com.example.dataexport.service;

import com.example.dataexport.dto.ExportJob;
import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.repository.RecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class ExportService {

    private final RecordRepository recordRepository;
    private final Map<String, ExportJob> jobStore = new ConcurrentHashMap<>();

    public String createExportJob(ExportRequest request) {
        // Validate request (basic validation)
        if (request.getFormat() == null || request.getColumns() == null || request.getColumns().isEmpty()) {
            throw new IllegalArgumentException("Format and columns are required");
        }

        String exportId = UUID.randomUUID().toString();
        ExportJob job = ExportJob.builder()
                .exportId(exportId)
                .request(request)
                .status("pending") // Initially pending until download starts
                .build();
        
        jobStore.put(exportId, job);
        return exportId;
    }

    public ExportJob getJob(String exportId) {
        return jobStore.get(exportId);
    }
}
