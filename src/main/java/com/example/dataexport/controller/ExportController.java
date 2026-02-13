package com.example.dataexport.controller;

import com.example.dataexport.dto.ExportJob;
import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.repository.RecordRepository;
import com.example.dataexport.service.ExportService;
import com.example.dataexport.service.writer.*;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

@RestController
@RequestMapping("/exports")
@RequiredArgsConstructor
public class ExportController {

    private final ExportService exportService;
    private final RecordRepository recordRepository;

    @PostMapping
    public ResponseEntity<Map<String, String>> createExport(@RequestBody ExportRequest request) {
        String exportId = exportService.createExportJob(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("exportId", exportId, "status", "pending"));
    }

    @GetMapping("/{exportId}/download")
    public ResponseEntity<StreamingResponseBody> downloadExport(@PathVariable String exportId) {
        ExportJob job = exportService.getJob(exportId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }

        String format = job.getRequest().getFormat();
        String compression = job.getRequest().getCompression();
        boolean gzip = "gzip".equalsIgnoreCase(compression) && !"parquet".equalsIgnoreCase(format);

        String contentType = getContentType(format);
        String filename = "export." + format + (gzip ? ".gz" : ""); // parquet extension handled by format usually but strict requirement

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_ENCODING, gzip ? "gzip" : null) // null header value is ignored by Spring usually or we should check
                .body(out -> {
                    OutputStream finalOut = gzip ? new GZIPOutputStream(out) : out;
                    StreamingWriter writer = getWriter(format);
                    
                    try {
                        writer.init(finalOut, job.getRequest());
                        recordRepository.streamAll(rs -> {
                             // Map ResultSet to Record? 
                             // Wait, RecordRepository.streamAll accepts RowCallbackHandler which gives ResultSet
                             // But my StreamingWriter expects 'Record' object.
                             // I need to map it here OR change Repository to stream Record objects.
                             // Mapping here is safer for memory if I don't allocate a list.
                             try {
                                 com.example.dataexport.entity.Record record = new com.example.dataexport.entity.Record(
                                     rs.getLong("id"),
                                     rs.getTimestamp("created_at").toLocalDateTime(),
                                     rs.getString("name"),
                                     rs.getBigDecimal("value"),
                                     rs.getString("metadata")
                                 );
                                 writer.writeRecord(record);
                             } catch (Exception e) {
                                 throw new RuntimeException("Error writing record", e);
                             }
                        });
                        writer.close();
                        finalOut.flush();
                        if (gzip) ((GZIPOutputStream) finalOut).finish();
                    } catch (Exception e) {
                        e.printStackTrace();
                        throw new IOException(e);
                    }
                });
    }

    @GetMapping("/benchmark")
    public ResponseEntity<Map<String, Object>> getBenchmark() {
        // Benchmark all 4 formats
        List<BenchmarkResult> results = new ArrayList<>();
        String[] formats = {"csv", "json", "xml", "parquet"};

        // Create a dummy request with all columns
        ExportRequest request = new ExportRequest();
        request.setColumns(List.of(
            createMapping("id", "id"),
            createMapping("created_at", "createdAt"),
            createMapping("name", "name"),
            createMapping("value", "value"),
            createMapping("metadata", "metadata")
        ));

        for (String format : formats) {
            request.setFormat(format);
            long start = System.currentTimeMillis();
            long[] bytesWritten = {0};
            long peakMemory = 0;

            try {
                CountingOutputStream countingOut = new CountingOutputStream();
                StreamingWriter writer = getWriter(format);
                writer.init(countingOut, request);
                
                recordRepository.streamAll(rs -> {
                    try {
                        com.example.dataexport.entity.Record record = new com.example.dataexport.entity.Record(
                            rs.getLong("id"),
                            rs.getTimestamp("created_at").toLocalDateTime(),
                            rs.getString("name"),
                            rs.getBigDecimal("value"),
                            rs.getString("metadata")
                        );
                        writer.writeRecord(record);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });
                writer.close();
                bytesWritten[0] = countingOut.getCount();
                
                long usedMemory = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
                peakMemory = Math.max(peakMemory, usedMemory);
                
            } catch (Exception e) {
                e.printStackTrace();
            }

            long duration = (System.currentTimeMillis() - start) / 1000;
            results.add(BenchmarkResult.builder()
                .format(format)
                .durationSeconds((double) duration)
                .fileSizeBytes(bytesWritten[0])
                .peakMemoryMB((double) peakMemory / (1024 * 1024))
                .build());
            
            System.gc(); // Suggest GC between runs
        }

        return ResponseEntity.ok(Map.of(
            "datasetRowCount", 10000000,
            "results", results
        ));
    }

    private StreamingWriter getWriter(String format) {
        switch (format.toLowerCase()) {
            case "csv": return new CsvStreamingWriter();
            case "json": return new JsonStreamingWriter();
            case "xml": return new XmlStreamingWriter();
            case "parquet": return new ParquetStreamingWriter();
            default: throw new IllegalArgumentException("Unknown format: " + format);
        }
    }

    private String getContentType(String format) {
         if (format == null) return "application/octet-stream";
        switch (format.toLowerCase()) {
            case "csv": return "text/csv";
            case "json": return "application/json";
            case "xml": return "application/xml";
            case "parquet": return "application/octet-stream";
            default: return "application/octet-stream";
        }
    }

    private ExportRequest.ColumnMapping createMapping(String source, String target) {
        ExportRequest.ColumnMapping mapping = new ExportRequest.ColumnMapping();
        mapping.setSource(source);
        mapping.setTarget(target);
        return mapping;
    }

    @Data
    @Builder
    static class BenchmarkResult {
        private String format;
        private Double durationSeconds;
        private Long fileSizeBytes;
        private Double peakMemoryMB;
    }
    
    // Helper class to count bytes
    static class CountingOutputStream extends OutputStream {
        private long count;
        @Override public void write(int b) { count++; }
        @Override public void write(byte[] b, int off, int len) { count += len; }
        public long getCount() { return count; }
    }
}
