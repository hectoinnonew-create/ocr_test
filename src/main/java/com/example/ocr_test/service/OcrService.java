package com.example.ocr_test.service;

import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;

@Slf4j
@Service
public class OcrService {

    @Value("${ocr.tessdata.path}")
    private String tessDataPath;

    @Value("${ocr.language}")
    private String language;

    public String extractText(File imageFile) throws TesseractException {
        log.info("Starting OCR for file: {}", imageFile.getName());
        ITesseract instance = new Tesseract();
        
        // application.properties에서 설정한 경로 사용
        instance.setDatapath(tessDataPath);
        
        // application.properties에서 설정한 언어 사용
        instance.setLanguage(language);

        return instance.doOCR(imageFile);
    }
}
