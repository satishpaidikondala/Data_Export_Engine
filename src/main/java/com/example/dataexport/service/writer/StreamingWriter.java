package com.example.dataexport.service.writer;

import com.example.dataexport.entity.Record;
import com.example.dataexport.dto.ExportRequest;
import java.io.IOException;
import java.io.OutputStream;

public interface StreamingWriter {
    /**
     * Writes headers or initialization data to the stream.
     */
    void init(OutputStream os, ExportRequest request) throws IOException;

    /**
     * Writes a single record to the stream.
     */
    void writeRecord(Record record) throws IOException;

    /**
     * Closes commands/tags/footers. Does NOT close the underlying stream.
     */
    void close() throws IOException;
}
