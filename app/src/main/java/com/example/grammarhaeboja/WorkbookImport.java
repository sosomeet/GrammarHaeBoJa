package com.example.grammarhaeboja;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class WorkbookImport {
    private static final long MAX_ARCHIVE_BYTES = 64L * 1024 * 1024;
    private static final int MAX_ARCHIVE_BOOKS = 100;
    private static final int MAX_ARCHIVE_QUESTIONS = 10000;
    private WorkbookImport() {}

    static JSONArray append(JSONArray books, String name, JSONArray questions) throws JSONException {
        long now = System.currentTimeMillis();
        return books.put(new JSONObject().put("name", name)
                .put("folder", "").put("createdAt", now).put("updatedAt", now).put("questions", questions));
    }

    static JSONArray readArchive(Context context, InputStream input) throws Exception {
        File file = File.createTempFile("question-books-", ".zip", context.getCacheDir());
        try {
            try (FileOutputStream output = new FileOutputStream(file)) {
                byte[] buffer = new byte[8192];
                long size = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > MAX_ARCHIVE_BYTES) throw archiveTooLarge(context);
                    output.write(buffer, 0, count);
                }
            }
            JSONArray books = new JSONArray();
            long workbookBytes = 0;
            int questionCount = 0;
            try (ZipFile zip = new ZipFile(file)) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    String path = entry.getName().replace('\\', '/');
                    String name = path.substring(path.lastIndexOf('/') + 1);
                    if (entry.isDirectory() || path.startsWith("__MACOSX/") || name.startsWith("~$")
                            || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) continue;
                    if (books.length() >= MAX_ARCHIVE_BOOKS || entry.getSize() < 0
                            || entry.getSize() > MAX_ARCHIVE_BYTES - workbookBytes) {
                        throw archiveTooLarge(context);
                    }
                    workbookBytes += entry.getSize();
                    JSONArray questions;
                    try (InputStream workbook = zip.getInputStream(entry)) {
                        questions = XlsxQuestions.read(workbook);
                    } catch (Exception error) {
                        String detail = error instanceof IllegalArgumentException ? error.getMessage()
                                : context.getString(R.string.excel_read_failed);
                        throw new IllegalArgumentException(context.getString(R.string.archive_workbook_failed, path, detail), error);
                    }
                    questionCount += questions.length();
                    if (questionCount > MAX_ARCHIVE_QUESTIONS) throw archiveTooLarge(context);
                    append(books, name.substring(0, name.length() - 5), questions);
                }
            }
            if (books.length() == 0) throw new IllegalArgumentException(context.getString(R.string.archive_no_workbooks));
            return books;
        } finally {
            file.delete();
        }
    }

    private static IllegalArgumentException archiveTooLarge(Context context) {
        return new IllegalArgumentException(context.getString(R.string.archive_too_large));
    }

    static void replace(JSONObject book, JSONArray questions) throws JSONException {
        Map<String, ArrayDeque<JSONObject>> previous = new LinkedHashMap<>();
        JSONArray old = book.getJSONArray("questions");
        for (int i = 0; i < old.length(); i++) {
            JSONObject question = old.getJSONObject(i);
            String key = questionKey(question);
            ArrayDeque<JSONObject> duplicates = previous.get(key);
            if (duplicates == null) {
                duplicates = new ArrayDeque<>();
                previous.put(key, duplicates);
            }
            duplicates.add(question);
        }
        for (int i = 0; i < questions.length(); i++) {
            JSONObject question = questions.getJSONObject(i);
            ArrayDeque<JSONObject> matches = previous.get(questionKey(question));
            if (matches == null || matches.isEmpty()) continue;
            JSONObject match = matches.remove();
            question.put("incorrect", match.optInt("incorrect")).put("correct", match.optInt("correct"))
                    .put("learned", match.optBoolean("learned"));
        }
        book.put("questions", questions);
    }

    private static String questionKey(JSONObject question) {
        return new JSONArray().put(question.optString("prompt"))
                .put(question.optJSONArray("choices")).put(question.optInt("answer")).toString();
    }
}
