package com.example.ocr_test.service;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.File;
import java.io.IOException;

@Slf4j
@SpringBootTest
class OcrServiceTest {

    @Autowired
    private OcrService ocrService;

    @Test
    void testOcrWithLocalFile() {
        // resources 폴더 내의 이미지 파일을 로드합니다.
        String resourcePath = "images/test_ocr_images.png";
        
        try {
            File imageFile = new ClassPathResource(resourcePath).getFile();

            if (!imageFile.exists()) {
                log.warn("테스트를 건너뜁니다: 리소스 파일이 존재하지 않습니다: {}", resourcePath);
                return;
            }

            log.info("OCR 분석 시작: {}", imageFile.getAbsolutePath());
            String result = ocrService.extractText(imageFile);
            log.info("=== OCR 결과 ===\n{}", result);

        } catch (IOException e) {
            log.error("테스트 이미지를 찾을 수 없습니다. src/test/resources/images/test_ocr_images.png 파일이 있는지 확인해주세요.", e);
            throw new RuntimeException("테스트 이미지 로드 실패", e);
        } catch (Throwable e) {
            log.error("OCR 처리 중 오류 발생:", e);
            throw new RuntimeException(e);
        }
    }
}
