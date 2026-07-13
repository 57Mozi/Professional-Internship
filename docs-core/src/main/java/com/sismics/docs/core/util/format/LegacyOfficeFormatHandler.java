package com.sismics.docs.core.util.format;

import com.google.common.io.Closer;
import com.sismics.util.mime.MimeType;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;

import java.awt.image.BufferedImage;
import java.nio.file.Path;

/**
 * 旧版 Office 文件格式处理器。
 */
public class LegacyOfficeFormatHandler implements FormatHandler {
    @Override
    public boolean accept(String mimeType) {
        return MimeType.OFFICE_DOCUMENT_LEGACY.equals(mimeType)
                || MimeType.OFFICE_SHEET_LEGACY.equals(mimeType);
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
        // 旧版 Office 转 PDF 后续可通过 LibreOffice/POI 扩展。
    }
}
