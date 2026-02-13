package com.example.dataexport.service.writer;

import com.example.dataexport.dto.ExportRequest;
import com.example.dataexport.entity.Record;
import com.example.dataexport.util.JsonUtil;
import com.fasterxml.jackson.databind.JsonNode;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class XmlStreamingWriter implements StreamingWriter {

    private XMLStreamWriter writer;
    private List<ExportRequest.ColumnMapping> columns;

    @Override
    public void init(OutputStream os, ExportRequest request) throws IOException {
        XMLOutputFactory factory = XMLOutputFactory.newInstance();
        try {
            writer = factory.createXMLStreamWriter(os, "UTF-8");
            writer.writeStartDocument("UTF-8", "1.0");
            writer.writeStartElement("records");
            this.columns = request.getColumns();
        } catch (XMLStreamException e) {
            throw new IOException("Failed to initialize XML writer", e);
        }
    }

    @Override
    public void writeRecord(Record record) throws IOException {
        try {
            writer.writeStartElement("record");
            for (ExportRequest.ColumnMapping col : columns) {
                String source = col.getSource();
                String target = col.getTarget();
                Object value = getValue(record, source);

                if ("metadata".equals(source) && value instanceof String) {
                    writer.writeStartElement(target);
                    writeJsonAsXml((String) value);
                    writer.writeEndElement();
                } else if (value != null) {
                    writer.writeStartElement(target);
                    writer.writeCharacters(value.toString());
                    writer.writeEndElement();
                }
            }
            writer.writeEndElement(); // record
        } catch (XMLStreamException e) {
            throw new IOException("Failed to write XML record", e);
        }
    }

    private void writeJsonAsXml(String json) throws XMLStreamException {
        try {
            JsonNode node = JsonUtil.readTree(json);
            writeNode(node);
        } catch (Exception e) {
            // fallback
            writer.writeCharacters(json);
        }
    }

    private void writeNode(JsonNode node) throws XMLStreamException {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                writer.writeStartElement(field.getKey());
                writeNode(field.getValue());
                writer.writeEndElement();
            }
        } else if (node.isArray()) {
            writer.writeStartElement("items"); // Wrapper for array items
            for (JsonNode item : node) {
                writer.writeStartElement("item");
                writeNode(item);
                writer.writeEndElement();
            }
            writer.writeEndElement();
        } else {
            writer.writeCharacters(node.asText());
        }
    }

    @Override
    public void close() throws IOException {
        try {
            if (writer != null) {
                writer.writeEndElement(); // records
                writer.writeEndDocument();
                writer.flush();
                // do not close underlying stream
            }
        } catch (XMLStreamException e) {
            throw new IOException("Failed to close XML writer", e);
        }
    }

    private Object getValue(Record record, String field) {
        switch (field) {
            case "id": return record.getId();
            case "name": return record.getName();
            case "value": return record.getValue();
            case "created_at": return record.getCreatedAt();
            case "metadata": return record.getMetadata();
            default: return null;
        }
    }
}
