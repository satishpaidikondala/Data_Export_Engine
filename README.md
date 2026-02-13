# Polyglot Data Export Engine

A high-performance, memory-efficient data export engine capable of streaming millions of records from PostgreSQL to CSV, JSON, XML, and Parquet formats. Built with Spring Boot and Docker, designed to run within strict memory constraints (<256MB).

## 🚀 Features
- **Streaming Export**: Exports 10M+ rows with constant low memory usage.
- **Multiple Formats**: Support for CSV, JSON (Streaming Array), XML (StAX), and Apache Parquet.
- **Dockerized**: One-command setup with `docker-compose`.
- **Automated Seeding**: Auto-generates 10 million test records on startup.
- **Compression**: Optional GZIP compression for text-based formats.
- **Benchmarking**: Built-in endpoint to measure performance metrics.

## 🛠️ Architecture
The application is designed around the **Streaming Pattern**:
1.  **Database**: Fetches data using `JdbcTemplate` with a `FETCH_SIZE` to keep the JDBC driver buffer small.
2.  **Service**: `ExportService` manages job states and delegates processing.
3.  **Writers**: Custom `StreamingWriter` implementations (using Jackson `JsonGenerator`, StAX `XMLStreamWriter`, and Parquet `AvroParquetWriter`) write data directly to the HTTP Response `OutputStream`.
4.  **Memory**: By avoiding in-memory lists and processing row-by-row, the application stays well under the 256MB limit.

## 📋 Prerequisites
- Docker
- Docker Compose

## ⚡ Quick Start

1.  **Clone the repository** (if not already done).
2.  **Start the services**:
    ```bash
    docker-compose up --build
    ```
    *Wait for the `db` service to initialize (it will generate 10M rows, which takes ~1-2 minutes).*
    
3.  **Access the API**: The application runs on `http://localhost:8080`.

## 🔌 API Documentation

### 1. Create Export Job
Initiate a new export job.

- **Endpoint**: `POST /exports`
- **Body**:
    ```json
    {
      "format": "csv",  // csv, json, xml, parquet
      "columns": [
        {"source": "id", "target": "ID"},
        {"source": "name", "target": "Full Name"},
        {"source": "value", "target": "Score"},
        {"source": "metadata", "target": "Meta"}
      ],
      "compression": "gzip" // optional
    }
    ```
- **Response**:
    ```json
    {
      "exportId": "550e8400-e29b-41d4-a716-446655440000",
      "status": "pending"
    }
    ```

### 2. Download Export
Stream the exported data.

- **Endpoint**: `GET /exports/{exportId}/download`
- **Response**: File download stream.

### 3. Run Benchmark
Run a performance test across all formats.

- **Endpoint**: `GET /exports/benchmark`
- **Response**:
    ```json
    {
      "datasetRowCount": 10000000,
      "results": [
        {
          "format": "csv",
          "durationSeconds": 12.5,
          "fileSizeBytes": 450000000,
          "peakMemoryMB": 145.2
        },
        ...
      ]
    }
    ```

## ⚙️ Configuration
Environment variables are defined in `.env.example`. 
- `DATABASE_URL`: JDBC URL for PostgreSQL.
- `POSTGRES_USER` / `POSTGRES_PASSWORD`: Database credentials.
- `JAVA_OPTS`: JVM options (e.g., `-Xmx200m`).

## 📁 Project Structure
- `src/main/java/.../service/writer`: Contains the streaming logic for each format.
- `init-db.sh`: Database schema and seeding script.
- `docker-compose.yml`: Service orchestration.