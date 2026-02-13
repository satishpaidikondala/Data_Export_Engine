package com.example.dataexport.service.writer;

import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.entity.Record;
import com.example.dataexport.util.JsonUtil;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.avro.Schema;
import org.apache.avro.SchemaBuilder;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.parquet.avro.AvroParquetWriter;
import org.apache.parquet.hadoop.ParquetWriter;
import org.apache.parquet.hadoop.metadata.CompressionCodecName;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class ParquetStreamingWriter implements StreamingWriter {

    private ParquetWriter<GenericRecord> writer;
    private Schema schema;
    private List<ExportRequest.ColumnMapping> columns;

    @Override
    public void init(OutputStream os, ExportRequest request) throws IOException {
        this.columns = request.getColumns();
        this.schema = generateSchema(request.getColumns());

        // ParquetWriter usually writes to a file, so we use our adapter
        StreamOutputFile outputFile = new StreamOutputFile(os);

        this.writer = AvroParquetWriter.<GenericRecord>builder(outputFile)
                .withSchema(schema)
                .withCompressionCodec(CompressionCodecName.SNAPPY)
                .withRowGroupSize(ParquetWriter.DEFAULT_BLOCK_SIZE)
                .withPageSize(ParquetWriter.DEFAULT_PAGE_SIZE)
                .build();
    }

    @Override
    public void writeRecord(Record record) throws IOException {
        GenericRecord avroRecord = new GenericData.Record(schema);

        for (ExportRequest.ColumnMapping col : columns) {
            String source = col.getSource();
            String target = col.getTarget();

            if ("metadata".equals(source)) {
                // Populate nested structure
                 String json = record.getMetadata();
                 try {
                     JsonNode node = JsonUtil.readTree(json);
                     GenericRecord metadataRecord = new GenericData.Record(schema.getField(target).schema());
                     
                     // Helper: Populate metadata fields (matching schema)
                     if (node.has("source")) metadataRecord.put("source", node.get("source").asText());
                     
                     if (node.has("location")) {
                         JsonNode locNode = node.get("location");
                         Schema locSchema = metadataRecord.getSchema().getField("location").schema();
                         GenericRecord locRecord = new GenericData.Record(locSchema);
                         if (locNode.has("lat")) locRecord.put("lat", locNode.get("lat").asDouble());
                         if (locNode.has("lon")) locRecord.put("lon", locNode.get("lon").asDouble());
                         metadataRecord.put("location", locRecord);
                     }
                     
                     if (node.has("tags")) {
                         List<String> tags = new ArrayList<>();
                         for (JsonNode tag : node.get("tags")) {
                             tags.add(tag.asText());
                         }
                         metadataRecord.put("tags", tags);
                     }
                     
                     avroRecord.put(target, metadataRecord);
                 } catch (Exception e) {
                     // Fallback or ignore
                 }
            } else {
                 avroRecord.put(target, getValue(record, source));
            }
        }
        writer.write(avroRecord);
    }

    @Override
    public void close() throws IOException {
        if (writer != null) {
            writer.close();
        }
    }

    private Schema generateSchema(List<ExportRequest.ColumnMapping> columns) {
        SchemaBuilder.FieldAssembler<Schema> assembler = SchemaBuilder.record("Record")
                .namespace("com.example.dataexport")
                .fields();

        for (ExportRequest.ColumnMapping col : columns) {
            String source = col.getSource();
            String target = col.getTarget();

            if ("metadata".equals(source)) {
                // Define nested schema matching seed data
                assembler.name(target).type().record("Metadata")
                        .fields()
                        .name("source").type().nullable().stringType().noDefault()
                        .name("location").type().record("Location").fields()
                            .name("lat").type().doubleType().noDefault()
                            .name("lon").type().doubleType().noDefault()
                            .endRecord().noDefault()
                        .name("tags").type().array().items().stringType().noDefault()
                        .endRecord().noDefault();
            } else {
                // Determine type based on source field name (simple mapping)
                switch (source) {
                    case "id": assembler.name(target).type().longType().noDefault(); break;
                    case "value": assembler.name(target).type().stringType().noDefault(); break; // decimal -> string safe for now
                    default: assembler.name(target).type().nullable().stringType().noDefault(); break;
                }
            }
        }
        return assembler.endRecord();
    }
    
    private Object getValue(Record record, String field) {
         switch (field) {
            case "id": return record.getId();
            case "name": return record.getName();
            case "value": return record.getValue() != null ? record.getValue().toString() : null; // Avro Decimal complex, simplify to string
            case "created_at": return record.getCreatedAt() != null ? record.getCreatedAt().toString() : null;
            default: return null;
        }
    }
}
