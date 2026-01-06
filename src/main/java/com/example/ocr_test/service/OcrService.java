package com.example.ocr_test.service;

import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

@Slf4j
@Service
public class OcrService {

    @Value("${ocr.tessdata.path}")
    private String tessDataPath;

    @Value("${ocr.language}")
    private String language;

    public String extractText(File imageFile) throws TesseractException {
        log.info("Starting OCR for file: {}", imageFile.getName());
        
        // 이미지 전처리 수행
        File processedFile = preprocessImage(imageFile);
        
        try {
            ITesseract instance = new Tesseract();
            instance.setDatapath(tessDataPath);
            instance.setLanguage(language);
            instance.setOcrEngineMode(1); // LSTM 모드
            instance.setPageSegMode(3);

            return instance.doOCR(processedFile);
        } finally {
            if (processedFile != null && !processedFile.equals(imageFile) && processedFile.exists()) {
                if (!processedFile.delete()) {
                    log.warn("Failed to delete temporary preprocessed file: {}", processedFile.getAbsolutePath());
                }
            }
        }
    }

    private File preprocessImage(File inputFile) {
        try {
            BufferedImage original = ImageIO.read(inputFile);
            if (original == null) {
                return inputFile;
            }

            // 1. 이미지 확대 (Upscaling) - 3배로 증가 (작은 글씨 및 복잡한 획 분리)
            int newWidth = original.getWidth() * 3;
            int newHeight = original.getHeight() * 3;
            BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_BYTE_GRAY);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(original, 0, 0, newWidth, newHeight, null);
            g.dispose();

            // 2. 미디언 필터 (Median Filter) - 노이즈 제거 (3x3)
            // 샤프닝 전에 노이즈를 줄여서 노이즈가 강조되는 것을 방지
            BufferedImage medianImg = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_BYTE_GRAY);
            int[] p = new int[9];
            for (int y = 1; y < newHeight - 1; y++) {
                for (int x = 1; x < newWidth - 1; x++) {
                    int k = 0;
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            p[k++] = scaled.getRGB(x + dx, y + dy) & 0xFF;
                        }
                    }
                    Arrays.sort(p);
                    int median = p[4];
                    int rgb = (median << 16) | (median << 8) | median;
                    medianImg.setRGB(x, y, rgb);
                }
            }

            // 3. 샤프닝 (Sharpening) - 글자 경계 뚜렷하게
            Kernel kernel = new Kernel(3, 3, new float[]{
                    0f, -1f, 0f,
                    -1f, 5f, -1f,
                    0f, -1f, 0f
            });
            ConvolveOp op = new ConvolveOp(kernel, ConvolveOp.EDGE_NO_OP, null);
            BufferedImage sharpened = op.filter(medianImg, null);

            int width = sharpened.getWidth();
            int height = sharpened.getHeight();
            
            int[] pixels = sharpened.getRGB(0, 0, width, height, null, 0, width);
            int[][] gray = new int[height][width];
            
            int minVal = 255;
            int maxVal = 0;

            for (int i = 0; i < pixels.length; i++) {
                int val = (pixels[i] >> 16) & 0xFF;
                gray[i / width][i % width] = val;
                if (val < minVal) minVal = val;
                if (val > maxVal) maxVal = val;
            }

            // 4. 대비 향상 (Contrast Stretching)
            if (maxVal > minVal) {
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        gray[y][x] = (gray[y][x] - minVal) * 255 / (maxVal - minVal);
                    }
                }
            }

            // 5. 적응형 이진화 (Adaptive Thresholding)
            long[][] integral = new long[height][width];
            for (int y = 0; y < height; y++) {
                long sum = 0;
                for (int x = 0; x < width; x++) {
                    sum += gray[y][x];
                    if (y == 0) {
                        integral[y][x] = sum;
                    } else {
                        integral[y][x] = sum + integral[y - 1][x];
                    }
                }
            }

            // 3배 확대에 맞춰 윈도우 크기 증가 (40 -> 60)
            int windowSize = 60;
            int C = 10; 
            
            int[][] binary = new int[height][width];

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int x1 = Math.max(0, x - windowSize / 2);
                    int y1 = Math.max(0, y - windowSize / 2);
                    int x2 = Math.min(width - 1, x + windowSize / 2);
                    int y2 = Math.min(height - 1, y + windowSize / 2);
                    
                    int count = (x2 - x1 + 1) * (y2 - y1 + 1);
                    
                    long sum = integral[y2][x2];
                    if (y1 > 0) sum -= integral[y1 - 1][x2];
                    if (x1 > 0) sum -= integral[y2][x1 - 1];
                    if (y1 > 0 && x1 > 0) sum += integral[y1 - 1][x1 - 1];
                    
                    double mean = (double) sum / count;
                    
                    if (gray[y][x] < mean - C) {
                        binary[y][x] = 0; // Text (Black)
                    } else {
                        binary[y][x] = 1; // Background (White)
                    }
                }
            }

            // 6. 노이즈 제거 (Noise Cleaning)
            for (int y = 1; y < height - 1; y++) {
                for (int x = 1; x < width - 1; x++) {
                    if (binary[y][x] == 0) {
                        int blackNeighbors = 0;
                        if (binary[y-1][x-1] == 0) blackNeighbors++;
                        if (binary[y-1][x] == 0) blackNeighbors++;
                        if (binary[y-1][x+1] == 0) blackNeighbors++;
                        if (binary[y][x-1] == 0) blackNeighbors++;
                        if (binary[y][x+1] == 0) blackNeighbors++;
                        if (binary[y+1][x-1] == 0) blackNeighbors++;
                        if (binary[y+1][x] == 0) blackNeighbors++;
                        if (binary[y+1][x+1] == 0) blackNeighbors++;

                        if (blackNeighbors <= 1) {
                            binary[y][x] = 1;
                        }
                    }
                }
            }

            BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (binary[y][x] == 0) {
                        result.setRGB(x, y, 0x000000);
                    } else {
                        result.setRGB(x, y, 0xFFFFFF);
                    }
                }
            }

            File tempFile = File.createTempFile("preprocessed_", ".png");
            ImageIO.write(result, "png", tempFile);
            
            log.info("Image preprocessing completed (3x Scale + Median + Sharpen + Contrast + Adaptive Threshold + Noise Clean).");
            return tempFile;

        } catch (IOException e) {
            log.warn("Image preprocessing failed. Using original image.", e);
            return inputFile;
        }
    }
}
