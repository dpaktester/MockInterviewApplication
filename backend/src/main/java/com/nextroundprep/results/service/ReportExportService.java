package com.nextroundprep.results.service;

import com.nextroundprep.results.dto.BucketScoreView;
import com.nextroundprep.results.dto.CalculationStepView;
import com.nextroundprep.results.dto.ResultResponse;
import com.nextroundprep.results.dto.SectionScoreView;
import com.nextroundprep.results.dto.SkillScoreView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

/**
 * Renders a result as a downloadable PDF or CSV (spec 11).
 *
 * <p>Both formats carry the same disclaimer and the same score derivation as
 * the web dashboard. A report that drops the "how" on its way to a file is
 * exactly the artefact that ends up being quoted out of context.
 *
 * <p>The PDF is laid out with the Standard 14 fonts only, so no font file has
 * to be shipped and the output is byte-stable across platforms.
 */
@Service
public class ReportExportService {

    private static final float MARGIN = 50f;
    private static final float LEADING = 14f;
    private static final float TITLE_SIZE = 18f;
    private static final float HEADING_SIZE = 12f;
    private static final float BODY_SIZE = 9.5f;

    /** CSV export: one section per block, with a blank line between blocks. */
    public String toCsv(ResultResponse result) {
        StringWriter out = new StringWriter();
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            csv.printRecord("Next Round Prep — assessment report");
            csv.printRecord("Session", result.sessionTitle());
            csv.printRecord("Status", result.sessionStatus());
            csv.printRecord("Computed at", result.computedAt());
            csv.printRecord("Disclaimer", result.disclaimer());
            csv.println();

            csv.printRecord("Summary");
            csv.printRecord("Metric", "Value");
            csv.printRecord("Overall percentage", plain(result.overallPercentage()));
            csv.printRecord("Overall raw marks", plain(result.overallScore()));
            csv.printRecord("Readiness", result.readinessLabel());
            csv.printRecord("Questions attempted", result.questionsAttempted());
            csv.printRecord("Questions total", result.questionsTotal());
            csv.printRecord("Time spent (seconds)", result.totalTimeSeconds());
            csv.printRecord("Coding test pass rate", plain(result.codingTestPassRate()));
            csv.printRecord("Requires human review", result.requiresHumanReview());
            csv.println();

            csv.printRecord("Sections");
            csv.printRecord(
                    "Section",
                    "Selected",
                    "Score",
                    "Max",
                    "Percentage",
                    "Configured weight",
                    "Normalised weight",
                    "Weighted contribution");
            for (SectionScoreView section : sections(result)) {
                csv.printRecord(
                        section.section(),
                        section.selected(),
                        plain(section.score()),
                        plain(section.maxScore()),
                        plain(section.percentage()),
                        plain(section.configuredWeight()),
                        plain(section.normalizedWeight()),
                        plain(section.weightedContribution()));
            }
            csv.println();

            csv.printRecord("Skill scores");
            csv.printRecord("Skill", "Score", "Max", "Percentage", "Attempted", "Correct");
            for (SkillScoreView skill : result.skillScores()) {
                csv.printRecord(
                        skill.skillName(),
                        plain(skill.score()),
                        plain(skill.maxScore()),
                        plain(skill.percentage()),
                        skill.questionsAttempted(),
                        skill.questionsCorrect());
            }
            csv.println();

            printBuckets(csv, "Topic accuracy", "Topic", result.topicScores());
            printBuckets(csv, "Difficulty performance", "Difficulty", result.difficultyScores());

            printList(csv, "Strengths", result.strengths());
            printList(csv, "Areas for improvement", result.improvementAreas());
            printList(csv, "Recommended topics", result.recommendedTopics());

            csv.printRecord("Score derivation");
            csv.printRecord("Step", "Calculation", "Result", "Note");
            for (CalculationStepView step : result.calculation()) {
                csv.printRecord(step.label(), step.formula(), step.result(), step.note());
            }
            csv.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not render CSV report", e);
        }
        return out.toString();
    }

    /** PDF export, paginated so a long skill list does not run off the page. */
    public byte[] toPdf(ResultResponse result) {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Writer writer = new Writer(document);
            writer.title("Next Round Prep — assessment report");
            writer.body(nullToDash(result.sessionTitle()));
            writer.body("Status: " + result.sessionStatus() + "   Computed: " + result.computedAt());
            writer.gap();

            writer.heading("Overall");
            writer.body(
                    "Score: "
                            + plain(result.overallPercentage())
                            + "%   ("
                            + plain(result.overallScore())
                            + " raw marks)");
            writer.body("Readiness: " + result.readinessLabel() + " — " + result.readinessGuidance());
            writer.body(
                    "Attempted "
                            + result.questionsAttempted()
                            + " of "
                            + result.questionsTotal()
                            + " question(s) in "
                            + (result.totalTimeSeconds() / 60)
                            + " minute(s).");
            if (result.codingTestPassRate() != null) {
                writer.body("Coding test pass rate: " + plain(result.codingTestPassRate()) + "%");
            }
            if (result.requiresHumanReview()) {
                writer.body("Note: some answers are still awaiting human review.");
            }
            writer.gap();

            writer.heading("Sections");
            for (SectionScoreView section : sections(result)) {
                if (!section.selected()) {
                    writer.body(
                            section.section()
                                    + ": not part of this interview (weight redistributed)");
                    continue;
                }
                writer.body(
                        section.section()
                                + ": "
                                + plain(section.score())
                                + "/"
                                + plain(section.maxScore())
                                + " = "
                                + plain(section.percentage())
                                + "%, weighted "
                                + plain(section.normalizedWeight())
                                + "% -> "
                                + plain(section.weightedContribution())
                                + " points");
            }
            writer.gap();

            if (!result.skillScores().isEmpty()) {
                writer.heading("Skills");
                for (SkillScoreView skill : result.skillScores()) {
                    writer.body(
                            skill.skillName()
                                    + ": "
                                    + plain(skill.percentage())
                                    + "% ("
                                    + skill.questionsCorrect()
                                    + "/"
                                    + skill.questionsAttempted()
                                    + " correct)");
                }
                writer.gap();
            }

            writeBullets(writer, "Strengths", result.strengths());
            writeBullets(writer, "Areas for improvement", result.improvementAreas());
            writeBullets(writer, "Recommended topics", result.recommendedTopics());

            writer.heading("How this score was calculated");
            for (CalculationStepView step : result.calculation()) {
                writer.body(step.label() + ": " + step.formula() + " = " + step.result());
                if (step.note() != null) {
                    writer.body("    " + step.note());
                }
            }
            writer.gap();

            writer.heading("Important");
            writer.body(result.disclaimer());
            writer.close();

            document.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not render PDF report", e);
        }
    }

    private List<SectionScoreView> sections(ResultResponse result) {
        List<SectionScoreView> sections = new ArrayList<>();
        sections.add(result.objective());
        sections.add(result.coding());
        sections.add(result.behavioral());
        return sections;
    }

    private void printBuckets(
            CSVPrinter csv, String heading, String label, List<BucketScoreView> buckets)
            throws IOException {
        csv.printRecord(heading);
        csv.printRecord(label, "Score", "Max", "Percentage", "Attempted", "Correct");
        for (BucketScoreView bucket : buckets) {
            csv.printRecord(
                    bucket.label(),
                    plain(bucket.score()),
                    plain(bucket.maxScore()),
                    plain(bucket.percentage()),
                    bucket.questionsAttempted(),
                    bucket.questionsCorrect());
        }
        csv.println();
    }

    private void printList(CSVPrinter csv, String heading, List<String> items) throws IOException {
        csv.printRecord(heading);
        for (String item : items) {
            csv.printRecord(item);
        }
        csv.println();
    }

    private void writeBullets(Writer writer, String heading, List<String> items) throws IOException {
        if (items.isEmpty()) {
            return;
        }
        writer.heading(heading);
        for (String item : items) {
            writer.body("- " + item);
        }
        writer.gap();
    }

    private static String plain(BigDecimal value) {
        if (value == null) {
            return "";
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0).toPlainString() : stripped.toPlainString();
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    /**
     * A minimal flowing-text writer over PDFBox.
     *
     * <p>PDFBox has no concept of a paragraph, so line breaking, wrapping and
     * page overflow are handled here rather than scattered through the report
     * code.
     */
    private static final class Writer {

        private static final PDType1Font REGULAR =
                new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private static final PDType1Font BOLD =
                new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        private final PDDocument document;
        private PDPage page;
        private PDPageContentStream stream;
        private float y;

        Writer(PDDocument document) throws IOException {
            this.document = document;
            newPage();
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - MARGIN;
        }

        void title(String text) throws IOException {
            write(text, BOLD, TITLE_SIZE);
            y -= 6;
        }

        void heading(String text) throws IOException {
            ensureSpace(LEADING * 2);
            write(text, BOLD, HEADING_SIZE);
        }

        void body(String text) throws IOException {
            for (String line : wrap(text, 105)) {
                write(line, REGULAR, BODY_SIZE);
            }
        }

        void gap() {
            y -= LEADING / 2;
        }

        private void write(String text, org.apache.pdfbox.pdmodel.font.PDFont font, float size)
                throws IOException {
            ensureSpace(LEADING);
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(sanitise(text));
            stream.endText();
            y -= LEADING;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < MARGIN) {
                newPage();
            }
        }

        /**
         * The Standard 14 fonts use WinAnsi, which has no glyph for an em dash
         * or a smart quote. Substituting is better than throwing on a report
         * because a skill name contained a Unicode character.
         */
        private String sanitise(String text) {
            if (text == null) {
                return "";
            }
            StringBuilder out = new StringBuilder(text.length());
            for (char c : text.toCharArray()) {
                out.append(
                        switch (c) {
                            case '\u2014', '\u2013' -> '-';
                            case '\u2018', '\u2019' -> '\'';
                            case '\u201C', '\u201D' -> '"';
                            case '\u2026' -> '.';
                            default -> c < 32 || c > 255 ? '?' : c;
                        });
            }
            return out.toString();
        }

        private List<String> wrap(String text, int width) {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isBlank()) {
                lines.add("");
                return lines;
            }
            StringBuilder line = new StringBuilder();
            for (String word : text.split("\\s+")) {
                if (line.length() + word.length() + 1 > width && line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) {
                    line.append(' ');
                }
                line.append(word);
            }
            if (line.length() > 0) {
                lines.add(line.toString());
            }
            return lines;
        }

        void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
