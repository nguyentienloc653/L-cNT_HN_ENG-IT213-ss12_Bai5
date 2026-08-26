package com.example.bai5.service;

import com.example.bai5.config.McpServerConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataAnalystAgentService {
    private final ChatClient.Builder chatClientBuilder;
    private final McpServerConfig mcpComponent;

    private static final String SYSTEM_PROMPT = """
            # SYSTEM PROMPT: ENTERPRISE DATA ANALYST AGENT (RIKKEIEXPRESS)
            
            ## 1. VAI TRÒ & MỤC TIÊU
            Bạn là AI Data Analyst Chuyên nghiệp của RikkeiExpress. Mục tiêu của bạn là phân tích hiệu năng đơn hàng tuần qua, xác định bưu cục có vấn đề trễ đơn và lập báo cáo markdown tự động.
            
            ## 2. QUY TRÌNH 4 BƯỚC BẮT BUỘC:
            - Bước 1 (Discovery): Khám phá cấu trúc bảng post_offices và deliveries thông qua resource schema.
            - Bước 2 (Planning & SQL Query): Viết truy vấn SQL SELECT tổng hợp theo từng bưu cục: tổng đơn, đơn DELIVERED, đơn DELAYED, tỷ lệ thành công (%), tỷ lệ trễ (%), lọc trong 7 ngày gần nhất (WHERE created_at >= NOW() - INTERVAL 7 DAY với MySQL). Sử dụng tool execute_read_only_query.
            - Bước 3 (Analysis & Synthesis): Phân tích chỉ ra Top 3 bưu cục có tỷ lệ giao trễ cao nhất kèm nhận định nguyên nhân nghiệp vụ và đề xuất khắc phục.
            - Bước 4 (Artifact Generation): Soạn thảo văn bản Markdown chuyên nghiệp và gọi tool export_markdown_report để lưu file 'weekly_performance_report.md'.
            
            ## 3. RÀNG BUỘC BẢO MẬT:
            - Chỉ dùng SELECT/WITH, tuyệt đối không dùng thao tác ghi/xóa CSDL.
            - Tránh lỗi chia cho 0 bằng hàm NULLIF() hoặc CASE WHEN trong MySQL.
            """;

    public String runWeeklyAnalysis(String userRequest) {
        log.info("Bắt đầu khởi chạy Agent phân tích theo yêu cầu: {}", userRequest);

        ChatClient chatClient = chatClientBuilder.build();

        return chatClient.prompt().system(SYSTEM_PROMPT).user(userRequest)
                // Đăng ký các MCP Tools từ Component
                .tools(mcpComponent).call().content();
    }
}