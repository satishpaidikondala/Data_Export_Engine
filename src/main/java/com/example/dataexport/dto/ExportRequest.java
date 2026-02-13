package com.example.dataexport.dto;

import java.util.List;
import lombok.Data;

@Data
public class ExportRequest {
    private String format; // csv, json, xml, parquet
    private List<ColumnMapping> columns;
    private String compression; // gzip or null

    @Data
    public static class ColumnMapping {
        private String source;
        private String target;
    }
}
