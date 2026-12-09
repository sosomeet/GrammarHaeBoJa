package com.example.grammarhaeboja;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.ArrayDeque;
import java.util.Map;

final class WorkbookImport {
    private WorkbookImport() {}

    static JSONArray append(JSONArray books, String name, JSONArray questions) throws JSONException {
        long now = System.currentTimeMillis();
        return books.put(new JSONObject().put("name", name)
                .put("folder", "").put("createdAt", now).put("updatedAt", now).put("questions", questions));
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
        return new JSONArray().put(question.optString("prompt")).put(question.optString("day"))
                .put(question.optJSONArray("choices")).put(question.optInt("answer")).toString();
    }
}
