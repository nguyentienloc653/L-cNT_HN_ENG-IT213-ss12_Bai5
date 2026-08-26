package com.example.bai5.config;

import com.example.bai5.security.SafeSqlValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class McpServerConfig {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private static final String REPORT_BASE_DIR = "C:/data/reports/";

    /**
     * 01 MCP Resource: Cung cấp DDL schema database
     */
    @McpResource(uri = "resource://db/logistics-schema", name = "Logistics Database Schema", description = "Cung cấp cấu trúc bảng post_offices và deliveries")
    public String getLogisticsSchema() {
        log.info("MCP Client đang đọc Resource Schema: resource://db/logistics-schema");
        return """
                -- MySQL Database Schema
                CREATE TABLE post_offices (
                    id VARCHAR(10) PRIMARY KEY,
                    name VARCHAR(100) NOT NULL,
                    city VARCHAR(50) NOT NULL,
                    region VARCHAR(20) NOT NULL
                );
                
                CREATE TABLE deliveries (
                    id VARCHAR(20) PRIMARY KEY,
                    tracking_code VARCHAR(20) UNIQUE NOT NULL,
                    post_office_id VARCHAR(10),
                    status VARCHAR(20) NOT NULL, -- 'DELIVERED', 'DELAYED', 'IN_TRANSIT', 'CANCELLED'
                    created_at TIMESTAMP NOT NULL,
                    delivered_at TIMESTAMP NULL,
                    shipping_fee DECIMAL(10,2) NOT NULL,
                    CONSTRAINT fk_post_office FOREIGN KEY (post_office_id) REFERENCES post_offices(id)
                );
                """;
    }

    /**
     * MCP Tool 1: Thực thi câu lệnh SELECT an toàn
     */
    @McpTool(name = "execute_read_only_query", description = "Thực thi câu truy vấn SQL SELECT an toàn trên database MySQL và trả về JSON danh sách bản ghi")
    public String executeReadOnlyQuery(@McpToolParam(description = "Câu lệnh SQL SELECT đã được tối ưu", required = true) String sqlQuery) {
        log.info("Đang thực thi MCP Tool execute_read_only_query với SQL: {}", sqlQuery);
        try {
            // 1. Kiểm tra bảo mật
            sqlQuery = SafeSqlValidator.validateAndSanitize(sqlQuery);

            // 2. Chạy truy vấn qua JDBC
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sqlQuery);

            // 3. Serialize sang JSON
            return objectMapper.writeValueAsString(rows);
        } catch (Exception e) {
            log.error("Lỗi khi thực thi execute_read_only_query", e);
            return "{\"error\": \"" + e.getMessage().replace("\"", "'") + "\"}";
        }
    }

    /**
     * MCP Tool 2: Ghi file Markdown an toàn chống Path Traversal
     */
    @McpTool(name = "export_markdown_report", description = "Ghi nội dung báo cáo Markdown an toàn vào thư mục C:/data/reports/")
    public String exportMarkdownReport(@McpToolParam(description = "Tên tệp tin (ví dụ: weekly_performance_report.md)", required = true) String fileName, @McpToolParam(description = "Nội dung báo cáo định dạng Markdown", required = true) String markdownContent) {
        log.info("Đang thực thi MCP Tool export_markdown_report: file={}", fileName);
        try {
            Path baseDirPath = Paths.get(REPORT_BASE_DIR).toAbsolutePath().normalize();
            Path targetFilePath = baseDirPath.resolve(fileName).normalize();

            // Chống tấn công Path Traversal (ví dụ: ../../Windows/...)
            if (!targetFilePath.startsWith(baseDirPath)) {
                throw new SecurityException("Phát hiện tấn công Path Traversal! Tên tệp tin không hợp lệ: " + fileName);
            }

            if (!Files.exists(baseDirPath)) {
                Files.createDirectories(baseDirPath);
            }

            Files.writeString(targetFilePath, markdownContent, StandardCharsets.UTF_8);
            return "Xuất tệp báo cáo thành công tại: " + targetFilePath.toString();
        } catch (IOException | SecurityException e) {
            log.error("Lỗi khi xuất file Markdown", e);
            return "Lỗi xuất file: " + e.getMessage();
        }
    }
}
