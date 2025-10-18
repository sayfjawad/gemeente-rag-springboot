package nl.gemeente.rag.util;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Utility for extracting text from PDF documents.
 * 
 * Uses Apache PDFBox for PDF processing.
 */
@Component
@Slf4j
public class PdfExtractor {

    /**
     * Extract text from PDF bytes.
     * 
     * @param pdfData PDF file as byte array
     * @return Extracted text or empty string on error
     */
    public String extractText(byte[] pdfData) {
        if (pdfData == null || pdfData.length == 0) {
            return "";
        }
        
        try (ByteArrayInputStream bis = new ByteArrayInputStream(pdfData)) {
            return extractText(bis);
        } catch (IOException e) {
            log.error("Failed to extract text from PDF bytes", e);
            return "";
        }
    }

    /**
     * Extract text from PDF input stream.
     * 
     * @param pdfStream PDF input stream
     * @return Extracted text or empty string on error
     */
    public String extractText(InputStream pdfStream) {
        if (pdfStream == null) {
            return "";
        }

        try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdfStream.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            return text != null ? text : "";
        } catch (IOException e) {
            log.error("Failed to extract text from PDF stream", e);
            return "";
        }
    }
}

