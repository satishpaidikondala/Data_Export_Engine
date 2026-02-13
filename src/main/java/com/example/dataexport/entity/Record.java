package com.example.dataexport.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Record {
    private Long id;
    private LocalDateTime createdAt;
    private String name;
    private BigDecimal value;
    // Storing as String to defer parsing until write time (some formats need string, some need object)
    private String metadata;
}
