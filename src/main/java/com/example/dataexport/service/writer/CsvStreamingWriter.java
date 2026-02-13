package com.example.dataexport.service.writer;

import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.entity.Record;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class CsvStreamingWriter implements StreamingWriter {

    private OutputStream outputStream;
    private List<ExportRequest.ColumnMapping> columns;

    @Override
    public void init(OutputStream os, ExportRequest request) throws IOException {
        this.outputStream = os;
        this.columns = request.getColumns();

        // Write Header
        StringBuilder header = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            header.append(escape(columns.get(i).getTarget()));
            if (i < columns.size() - 1) {
                header.append(",");
            }
        }
        header.append("\n");
        outputStream.write(header.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void writeRecord(Record record) throws IOException {
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            Object value = getValue(record, columns.get(i).getSource());
            row.append(escape(value != null ? value.toString() : ""));
            if (i < columns.size() - 1) {
                row.append(",");
            }
        }
        row.append("\n");
        outputStream.write(row.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() throws IOException {
        // Nothing to close for CSV specific logic (we don't close the OutputStream)
        outputStream.flush();
    }

    private Object getValue(Record record, String field) {
        switch (field) {
            case "id": return record.getId();
            case "name": return record.getName();
            case "value": return record.getValue();
            case "created_at": return record.getCreatedAt();
            case "metadata": return record.getMetadata(); // Return raw JSON string
            default: return "";
        }
    }

    private String escape(String data) {
        if (data == null) return "";
        String escapedData = data.replaceAll("\"", "\"\"");
        if (data.contains(",") || data.contains("\n") || data.contains("\"")) {
            return "\"" + escapedData + "\"";
        }
        return data;
    }
}
