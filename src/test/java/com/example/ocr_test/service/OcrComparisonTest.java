package com.example.ocr_test.service;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.File;
import java.io.IOException;

@Slf4j
@SpringBootTest
class OcrComparisonTest {

    @Autowired
    private OcrService tesseractService;

    @Autowired
    private NaverOcrService naverService;

    @Value("${naver.ocr.url}")
    private String naverUrl;

    @Test
    @DisplayName("Tesseract vs Naver OCR 성능 및 결과 비교")
    void compareOcrServices() throws IOException {
        // 테스트 이미지 파일 로드
        ClassPathResource resource = new ClassPathResource("images/test_ocr_images.png");
        if (!resource.exists()) {
            log.warn("테스트 이미지가 존재하지 않아 테스트를 건너뜁니다.");
            return;
        }
        File file = resource.getFile();

        log.info("=== OCR Comparison Start ===");
        log.info("Target File: {}", file.getName());

        // 1. Tesseract (Local) 실행
        long startTess = System.currentTimeMillis();
        String tessResult = "";
        try {
            tessResult = tesseractService.extractText(file);
        } catch (Exception e) {
            log.error("Tesseract Error", e);
            tessResult = "Error: " + e.getMessage();
        }
        long endTess = System.currentTimeMillis();
        long timeTess = endTess - startTess;

        // 2. Naver CLOVA OCR (API) 실행
        long startNaver = System.currentTimeMillis();
        String naverResult = "";
        
        // API 설정이 비어있으면 스킵
        if (naverUrl == null || naverUrl.isEmpty()) {
            log.warn("Naver OCR URL is not configured. Skipping Naver OCR test.");
            naverResult = "Skipped (Config missing)";
        } else {
            try {
                naverResult = naverService.extractText(file);
            } catch (Exception e) {
                log.error("Naver OCR Error", e);
                naverResult = "Error: " + e.getMessage();
            }
        }
        long endNaver = System.currentTimeMillis();
        long timeNaver = endNaver - startNaver;

        // 3. 결과 비교 출력
        log.info("--------------------------------------------------");
        log.info("[1] Tesseract OCR (Local)");
        log.info("Time: {} ms", timeTess);
        log.info("Result:\n{}", tessResult.trim());
        log.info("--------------------------------------------------");
        log.info("[2] Naver CLOVA OCR (API)");
        log.info("Time: {} ms", timeNaver);
        log.info("Result:\n{}", naverResult.trim());
        log.info("--------------------------------------------------");
        
        // 간단한 길이 비교 (정확도 지표는 아니지만 참고용)
        log.info("Text Length Comparison -> Tesseract: {}, Naver: {}", tessResult.length(), naverResult.length());
    }
}
