package com.example.ocr_test.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NaverOcrService {

    @Value("${naver.ocr.url}")
    private String apiUrl;

    @Value("${naver.ocr.secret}")
    private String secretKey;

    private final RestClient restClient = RestClient.create();

    public String extractText(File file) {
        if (file == null || !file.exists()) {
            throw new IllegalArgumentException("File does not exist");
        }

        try {
            // 1. 파일 -> Base64 인코딩
            byte[] fileContent = Files.readAllBytes(file.toPath());
            String base64Image = Base64.getEncoder().encodeToString(fileContent);
            String format = getFileExtension(file.getName());

            // 2. 요청 객체 생성
            NaverOcrRequest request = new NaverOcrRequest(
                    "V2",
                    System.currentTimeMillis() + "_" + UUID.randomUUID().toString(),
                    System.currentTimeMillis(),
                    "ko", // 언어 설정 (필요시 변경)
                    List.of(new NaverOcrImage(format, base64Image, "test_image"))
            );

            log.info("Sending request to Naver OCR API...");

            // 3. API 호출
            NaverOcrResponse response = restClient.post()
                    .uri(apiUrl)
                    .header("X-OCR-SECRET", secretKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(NaverOcrResponse.class);

            // 4. 응답 파싱
            if (response != null && response.images() != null && !response.images().isEmpty()) {
                return response.images().get(0).fields().stream()
                        .map(Field::inferText)
                        .collect(Collectors.joining(" "));
            }

            return "";

        } catch (IOException e) {
            log.error("Failed to read file", e);
            throw new RuntimeException("File read error", e);
        } catch (Exception e) {
            log.error("Naver OCR API call failed", e);
            throw new RuntimeException("OCR API error", e);
        }
    }

    private String getFileExtension(String fileName) {
        int lastIndexOf = fileName.lastIndexOf(".");
        if (lastIndexOf == -1) {
            return "jpg"; // default
        }
        return fileName.substring(lastIndexOf + 1).toLowerCase();
    }

    // --- DTO Records ---
    record NaverOcrRequest(String version, String requestId, long timestamp, String lang, List<NaverOcrImage> images) {}
    record NaverOcrImage(String format, String data, String name) {}
    
    record NaverOcrResponse(String version, String requestId, long timestamp, List<ImageResult> images) {}
    record ImageResult(String uid, String name, String inferResult, String message, List<Field> fields) {}
    record Field(String inferText, double inferConfidence) {}
}
