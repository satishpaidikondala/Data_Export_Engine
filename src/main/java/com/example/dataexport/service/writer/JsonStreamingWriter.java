package com.example.dataexport.service.writer;

import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.entity.Record;
import com.example.dataexport.util.JsonUtil;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

public class JsonStreamingWriter implements StreamingWriter {

    private JsonGenerator jsonGenerator;
    private List<ExportRequest.ColumnMapping> columns;
    private static final ObjectMapper mapper = JsonUtil.getMapper();

    @Override
    public void init(OutputStream os, ExportRequest request) throws IOException {
        JsonFactory factory = new JsonFactory();
        this.jsonGenerator = factory.createGenerator(os);
        this.jsonGenerator.setCodec(mapper);
        this.columns = request.getColumns();
        
        this.jsonGenerator.writeStartArray(); // [
    }

    @Override
    public void writeRecord(Record record) throws IOException {
        jsonGenerator.writeStartObject(); // {
        
        for (ExportRequest.ColumnMapping col : columns) {
            String source = col.getSource();
            String target = col.getTarget();
            
            Object value = getValue(record, source);
            
            if (value instanceof String && "metadata".equals(source)) {
                // Special handling for metadata: write as raw tree
                // Special handling for metadata: write raw JSON string to avoid parsing overhead
                if (value != null) {
                   jsonGenerator.writeFieldName(target);
                   jsonGenerator.writeRawValue((String) value);
                } else {
                   jsonGenerator.writeNullField(target);
                }
            } else {
                jsonGenerator.writeObjectField(target, value);
            }
        }
        
        jsonGenerator.writeEndObject(); // }
    }

    @Override
    public void close() throws IOException {
        if (jsonGenerator != null) {
            jsonGenerator.writeEndArray(); // ]
            jsonGenerator.flush();
            // Do not close the underlying stream, checking implementation details usually indicates closing generator closes stream? 
            // Jackson's disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET) can prevent this.
            // But for StreamingResponseBody, closing the stream is generally fine at the end.
            // Let's rely on standard flush.
        }
    }
    
    private Object getValue(Record record, String field) {
        switch (field) {
            case "id": return record.getId();
            case "name": return record.getName();
            case "value": return record.getValue();
            case "created_at": return record.getCreatedAt(); // Jackson will serialize date
            case "metadata": return record.getMetadata();
            default: return null;
        }
    }
}
