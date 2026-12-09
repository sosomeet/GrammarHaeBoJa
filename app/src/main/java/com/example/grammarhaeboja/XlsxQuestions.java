package com.example.grammarhaeboja;

import android.util.Xml;
import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class XlsxQuestions {
    private static final String[] HEADERS = {
        "문제", "선지1", "해설1", "선지2", "해설2", "선지3", "해설3",
        "선지4", "해설4", "정답"
    };
    private static final String CATEGORY = "Category";
    static final String FORMAT = android.text.TextUtils.join(" | ", HEADERS) + " | " + CATEGORY;
    private static final int MAX_BYTES = 32 * 1024 * 1024;

    private XlsxQuestions() {}

    static JSONArray read(InputStream input) throws Exception {
        Map<String, byte[]> entries = unzip(input);
        String sheetId = attribute(entries.get("xl/workbook.xml"), "sheet", null, "id");
        String target = attribute(entries.get("xl/_rels/workbook.xml.rels"),
                "Relationship", sheetId, "Target");
        if (sheetId == null || target == null) {
            throw new IllegalArgumentException("Excel 첫 번째 시트를 찾을 수 없습니다.");
        }
        String sheet = URI.create("/xl/workbook.xml").resolve(target).normalize().getPath();
        List<String> strings = sharedStrings(entries.get("xl/sharedStrings.xml"));
        XmlPullParser xml = parser(entries.get(sheet.substring(1)));
        JSONArray questions = new JSONArray();
        boolean header = false;
        int row = 0;
        int column = -1;
        int categoryColumn = -1;
        String[] cells = new String[HEADERS.length + 2];
        for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
            if (event == XmlPullParser.START_TAG && "row".equals(xml.getName())) {
                row = number(xml.getAttributeValue(null, "r"), row + 1);
                column = -1;
                Arrays.fill(cells, "");
            } else if (event == XmlPullParser.START_TAG && "c".equals(xml.getName())) {
                column = column(xml.getAttributeValue(null, "r"), column + 1);
                String type = xml.getAttributeValue(null, "t");
                String value = cellText(xml).trim();
                if (column >= cells.length) continue;
                if ("s".equals(type)) {
                    int index = number(value, -1);
                    if (index < 0 || index >= strings.size()) throw invalid(row, "셀 문자열을 읽을 수 없습니다.");
                    value = strings.get(index).trim();
                }
                cells[column] = value;
            } else if (event == XmlPullParser.END_TAG && "row".equals(xml.getName())) {
                if (empty(cells)) continue;
                if (!header) {
                    if (!Arrays.equals(Arrays.copyOf(cells, HEADERS.length), HEADERS)) {
                        throw invalid(row, "열 순서는 " + FORMAT + "입니다.");
                    }
                    categoryColumn = categoryColumn(cells, row);
                    header = true;
                    continue;
                }
                JSONObject question = question(cells, row);
                if (categoryColumn >= 0 && !cells[categoryColumn].isEmpty()) {
                    question.put("category", cells[categoryColumn]);
                }
                questions.put(question);
            }
        }
        if (questions.length() == 0) throw new IllegalArgumentException("첫 번째 시트에 출제할 문제가 없습니다.");
        return questions;
    }

    private static boolean empty(String[] cells) {
        for (String cell : cells) if (!cell.isEmpty()) return false;
        return true;
    }

    private static int categoryColumn(String[] cells, int row) {
        int firstExtra = HEADERS.length;
        String first = cells[firstExtra];
        String second = cells[firstExtra + 1];
        if (CATEGORY.equalsIgnoreCase(first) && second.isEmpty()) return firstExtra;
        // Older files may contain a grouping column before the optional Category.
        if (first.isEmpty() || "Day".equalsIgnoreCase(first)
                || "Unit".equalsIgnoreCase(first) || "단원".equals(first)) {
            if (CATEGORY.equalsIgnoreCase(second)) return firstExtra + 1;
            if (second.isEmpty()) return -1;
        }
        throw invalid(row, "열 순서는 " + FORMAT + "입니다.");
    }

    private static JSONObject question(String[] cells, int row) throws Exception {
        if (cells[0].isEmpty()) throw invalid(row, "문제를 입력하세요.");
        if (!cells[9].matches("[1-4]")) throw invalid(row, "정답은 선지 번호 1~4로 입력하세요.");
        JSONArray choices = new JSONArray();
        JSONArray explanations = new JSONArray();
        for (int i = 1; i <= 7; i += 2) {
            if (cells[i].isEmpty()) throw invalid(row, "선지 네 개를 모두 입력하세요.");
            choices.put(cells[i]);
            explanations.put(cells[i + 1]);
        }
        return new JSONObject().put("prompt", cells[0]).put("choices", choices)
                .put("explanations", explanations).put("answer", Integer.parseInt(cells[9]) - 1);
    }

    private static IllegalArgumentException invalid(int row, String message) {
        return new IllegalArgumentException("Excel " + row + "행 · " + message);
    }

    private static Map<String, byte[]> unzip(InputStream input) throws Exception {
        Map<String, byte[]> files = new HashMap<>();
        byte[] buffer = new byte[8192];
        int total = 0;
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                boolean keep = name.startsWith("xl/") && (name.endsWith(".xml") || name.endsWith(".rels"));
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                int size;
                while ((size = zip.read(buffer)) != -1) {
                    total += size;
                    if (total > MAX_BYTES) throw new IllegalArgumentException("Excel 파일이 너무 큽니다.");
                    if (keep) output.write(buffer, 0, size);
                }
                if (keep) files.put(name, output.toByteArray());
            }
        }
        return files;
    }

    private static XmlPullParser parser(byte[] data) throws Exception {
        if (data == null) throw new IllegalArgumentException(".xlsx 파일을 선택하세요. 첫 번째 시트를 읽을 수 없습니다.");
        XmlPullParser xml = Xml.newPullParser();
        xml.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
        if (xml.getFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL)) {
            xml.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false);
        }
        xml.setInput(new ByteArrayInputStream(data), null);
        return xml;
    }

    private static String attribute(byte[] data, String tag, String id, String name) throws Exception {
        XmlPullParser xml = parser(data);
        for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
            if (event != XmlPullParser.START_TAG || !tag.equals(xml.getName())) continue;
            if (id != null && !id.equals(xml.getAttributeValue(null, "Id"))) continue;
            for (int i = 0; i < xml.getAttributeCount(); i++) {
                if (name.equals(xml.getAttributeName(i))) return xml.getAttributeValue(i);
            }
            return null;
        }
        return null;
    }

    private static List<String> sharedStrings(byte[] data) throws Exception {
        List<String> result = new ArrayList<>();
        if (data == null) return result;
        XmlPullParser xml = parser(data);
        for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
            if (event == XmlPullParser.START_TAG && "si".equals(xml.getName())) result.add(cellText(xml));
        }
        return result;
    }

    private static String cellText(XmlPullParser xml) throws Exception {
        int depth = xml.getDepth();
        StringBuilder text = new StringBuilder();
        for (int event = xml.next(); event != XmlPullParser.END_DOCUMENT; event = xml.next()) {
            if (event == XmlPullParser.END_TAG && xml.getDepth() == depth) break;
            if (event != XmlPullParser.START_TAG) continue;
            if ("t".equals(xml.getName()) || "v".equals(xml.getName())) text.append(xml.nextText());
        }
        return text.toString();
    }

    private static int column(String reference, int fallback) {
        if (reference == null) return fallback;
        int result = 0;
        for (int i = 0; i < reference.length(); i++) {
            char letter = reference.charAt(i);
            if (letter < 'A' || letter > 'Z') break;
            result = result * 26 + letter - 'A' + 1;
            if (result > HEADERS.length + 2) return HEADERS.length + 2;
        }
        return result == 0 ? fallback : result - 1;
    }

    private static int number(String text, int fallback) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
