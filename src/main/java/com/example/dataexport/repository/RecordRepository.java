package com.example.dataexport.repository;

import com.example.dataexport.entity.Record;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.stream.Stream;

@Repository
@RequiredArgsConstructor
public class RecordRepository {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Streams all records from the database using a cursor.
     * The handler is called for each row, allowing the caller to process/write it immediately.
     */
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public void streamAll(RowCallbackHandler handler) {
        jdbcTemplate.setFetchSize(1000); // Critical for streaming: fetch in chunks
        jdbcTemplate.query("SELECT id, created_at, name, value, metadata FROM records", handler);
    }
}
