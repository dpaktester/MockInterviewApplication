package com.nextroundprep.document.service;

import com.nextroundprep.common.exception.UnsupportedFormatException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

/**
 * Pulls plain text out of a PDF, DOCX or text upload.
 *
 * <p><b>The declared content type is not trusted.</b> A browser sends whatever
 * the operating system guessed from the file extension, and an attacker sends
 * whatever they like, so the first bytes of the file decide how it is parsed.
 * A PDF renamed to {@code .docx} is read as a PDF; a ZIP bomb renamed to
 * {@code .pdf} fails the sniff and is rejected rather than handed to a parser.
 *
 * <p>Extraction is also capped. A pathological document can expand enormously
 * relative to its upload size, and an unbounded string would be copied into
 * the database, the JSON response and every later skill match.
 */
@Component
public class TextExtractor {

    /** Enough for a long résumé; far short of what a decompression bomb produces. */
    static final int MAX_EXTRACTED_CHARS = 200_000;

    private static final byte[] PDF_MAGIC = {0x25, 0x50, 0x44, 0x46}; // %PDF
    private static final byte[] ZIP_MAGIC = {0x50, 0x4B, 0x03, 0x04}; // PK.. (DOCX is a zip)

    /** What the bytes actually are, regardless of what the upload claimed. */
    public enum Format {
        PDF,
        DOCX,
        PLAIN_TEXT
    }

    /**
     * Sniffs the format from the leading bytes, falling back to the declared
     * type only for plain text, which has no magic number to check.
     */
    public Format detect(byte[] content, String declaredContentType) {
        if (startsWith(content, PDF_MAGIC)) {
            return Format.PDF;
        }
        if (startsWith(content, ZIP_MAGIC)) {
            return Format.DOCX;
        }
        String declared = declaredContentType == null ? "" : declaredContentType.toLowerCase(Locale.ROOT);
        if (declared.startsWith("text/")) {
            return Format.PLAIN_TEXT;
        }
        throw new UnsupportedFormatException(
                "The file does not look like a PDF, a Word document or plain text");
    }

    /**
     * Extracts text, or throws {@link UnsupportedFormatException} when the
     * document cannot be read.
     *
     * <p>A failure here is survivable: document upload is optional and the
     * caller records the reason and carries on.
     */
    public String extract(byte[] content, String declaredContentType) {
        Format format = detect(content, declaredContentType);
        try {
            String text =
                    switch (format) {
                        case PDF -> fromPdf(content);
                        case DOCX -> fromDocx(content);
                        case PLAIN_TEXT -> new String(content, StandardCharsets.UTF_8);
                    };
            return normalise(text);
        } catch (IOException | RuntimeException e) {
            throw new UnsupportedFormatException(
                    "The " + format.name().toLowerCase(Locale.ROOT) + " file could not be read: "
                            + rootMessage(e));
        }
    }

    private String fromPdf(byte[] content) throws IOException {
        try (PDDocument document = Loader.loadPDF(content)) {
            if (document.isEncrypted()) {
                throw new UnsupportedFormatException("Password-protected PDFs cannot be read");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(document);
        }
    }

    private String fromDocx(byte[] content) throws IOException {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content));
                XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }

    /**
     * Collapses the whitespace a PDF extractor leaves behind and truncates to
     * the cap. Line structure is kept — a résumé's lines carry meaning — but
     * runs of blank lines and trailing spaces are not.
     */
    private String normalise(String raw) {
        String text = raw == null ? "" : raw.replace("\r\n", "\n").replace('\r', '\n');
        text = text.replaceAll("[ \\t\\x0B\\f]+", " ");
        text = text.replaceAll(" *\\n *", "\n");
        text = text.replaceAll("\\n{3,}", "\n\n").trim();
        return text.length() > MAX_EXTRACTED_CHARS ? text.substring(0, MAX_EXTRACTED_CHARS) : text;
    }

    private static boolean startsWith(byte[] content, byte[] prefix) {
        if (content == null || content.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (content[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String rootMessage(Throwable error) {
        Throwable cursor = error;
        while (cursor.getCause() != null && cursor.getCause() != cursor) {
            cursor = cursor.getCause();
        }
        String message = cursor.getMessage();
        return message == null ? cursor.getClass().getSimpleName() : message;
    }
}
