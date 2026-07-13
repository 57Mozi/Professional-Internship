package com.sismics.docs.core.util.format;

import com.google.common.io.Closer;
import com.sismics.util.mime.MimeType;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * Excel spreadsheet format handler.
 */
public class XlsxFormatHandler implements FormatHandler {
    @Override
    public boolean accept(String mimeType) {
        return MimeType.OFFICE_SHEET.equals(mimeType);
    }

    @Override
    public BufferedImage generateThumbnail(Path file) {
        return null;
    }

    @Override
    public String extractContent(String language, Path file) {
        return "";
    }

    @Override
    public void appendToPdf(Path file, PDDocument doc, boolean fitImageToPage, int margin, MemoryUsageSetting memUsageSettings, Closer closer) {
        // Spreadsheet PDF conversion can be added here later.
    }
}
