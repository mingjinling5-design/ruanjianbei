import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class PdfAuditTool {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: PdfAuditTool <pdf-file> [keywords...]");
            System.exit(2);
        }
        File pdfFile = new File(args[0]);
        List<String> keywords = args.length > 1
                ? Arrays.asList(Arrays.copyOfRange(args, 1, args.length))
                : List.of();
        try (PDDocument pdf = Loader.loadPDF(pdfFile)) {
            int pageCount = pdf.getNumberOfPages();
            int pagesWithText = 0;
            int pagesWithImages = 0;
            int totalImages = 0;
            int totalChars = 0;
            List<String> sparsePages = new ArrayList<>();
            List<String> imagePages = new ArrayList<>();
            List<String> keywordHits = new ArrayList<>();

            for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
                int pageNo = pageIndex + 1;
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                stripper.setStartPage(pageNo);
                stripper.setEndPage(pageNo);
                String text = normalize(stripper.getText(pdf));
                int chars = text.replaceAll("\\s+", "").length();
                totalChars += chars;
                if (chars > 0) {
                    pagesWithText++;
                }
                if (chars < 20) {
                    sparsePages.add(pageNo + ":" + chars);
                }

                int imageCount = countImages(pdf.getPage(pageIndex).getResources());
                totalImages += imageCount;
                if (imageCount > 0) {
                    pagesWithImages++;
                    imagePages.add(pageNo + ":" + imageCount);
                }

                for (String keyword : keywords) {
                    if (!keyword.isBlank() && text.contains(keyword)) {
                        keywordHits.add(keyword + "@page-" + pageNo + " chars=" + chars + " text=" + preview(text));
                    }
                }
            }

            System.out.println("file=" + pdfFile.getAbsolutePath());
            System.out.println("pages=" + pageCount);
            System.out.println("pagesWithText=" + pagesWithText);
            System.out.println("totalTextCharsNoWhitespace=" + totalChars);
            System.out.println("sparseTextPages=" + sparsePages);
            System.out.println("xobjectImages=" + totalImages);
            System.out.println("pagesWithXobjectImages=" + pagesWithImages);
            System.out.println("xobjectImagePages=" + imagePages);
            System.out.println("keywordHits=" + keywordHits);
        }
    }

    private static int countImages(PDResources resources) throws Exception {
        if (resources == null) {
            return 0;
        }
        int count = 0;
        for (COSName name : resources.getXObjectNames()) {
            PDXObject xObject = resources.getXObject(name);
            if (xObject instanceof PDImageXObject) {
                count++;
            } else if (xObject instanceof PDFormXObject form) {
                count += countImages(form.getResources());
            }
        }
        return count;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replace("\u0000", "").strip();
    }

    private static String preview(String value) {
        String compact = value.replaceAll("\\s+", " ").strip();
        return compact.length() > 120 ? compact.substring(0, 120) : compact;
    }
}
