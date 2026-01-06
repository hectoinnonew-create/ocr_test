package com.example.ocr_test.service;

import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.TesseractException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;

import java.io.File;
import java.io.IOException;

@Slf4j
@SpringBootTest
class SpecificImageTest {

    @Autowired
    private OcrService ocrService;

    @Test
    void testSpecificImage() {
        try {
            File imageFile = new ClassPathResource("images/20260106_test_001.png").getFile();
            String result = ocrService.extractText(imageFile);
            log.info("OCR Result:\n{}", result);
        } catch (IOException | TesseractException e) {
            log.error("Error processing image", e);
        }
    }
}
