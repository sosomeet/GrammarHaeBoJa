package com.example.grammarhaeboja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private static final int PURPLE = 0xff9d00ff;
    private static final int DARK_PURPLE = 0xff7600c2;
    private static final int WHITE = Color.WHITE;
    private static final int BACKGROUND = 0xfff6f7f9;
    private static final int BORDER = 0xffe5e8eb;
    private static final int TEXT = 0xff111111;
    private static final int MUTED = 0xff586473;
    private static final int GREEN = 0xff11643e;
    private static final int PALE_GREEN = 0xffe4f7ed;
    private static final int RED = 0xff9f3030;
    private static final int PALE_RED = 0xfffceaea;

    private SharedPreferences storage;
    private JSONArray books;
    private LinearLayout body;
    private ScrollView scroll;
    private int bookIndex = -1;
    private int homePage = 1;
    private int unit;
    private int[] quiz;
    private int index;
    private int picked = -1;
    private int correct;
    private boolean importing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        storage = getSharedPreferences("question-books", MODE_PRIVATE);
        try {
            books = new JSONArray(storage.getString("books", "[]"));
        } catch (JSONException error) {
            books = new JSONArray();
        }
        if (state != null) {
            bookIndex = state.getInt("book", -1);
            if (bookIndex >= books.length()) bookIndex = -1;
            homePage = state.getInt("homePage", 1);
            unit = state.getInt("unit");
            quiz = bookIndex < 0 ? null : state.getIntArray("quiz");
            if (quiz != null) {
                index = state.getInt("index");
                picked = state.getInt("picked", -1);
                correct = state.getInt("correct");
                if (index == quiz.length) showResult();
                else showQuestion();
                return;
            }
            if (unit > 0) {
                showUnit(unit);
                return;
            }
            if (bookIndex >= 0) {
                showDays(bookIndex);
                return;
            }
        }
        showLibrary();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("book", bookIndex);
        state.putInt("homePage", homePage);
        state.putInt("unit", unit);
        state.putIntArray("quiz", quiz);
        state.putInt("index", index);
        state.putInt("picked", picked);
        state.putInt("correct", correct);
    }

    private void screen() {
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(body);
        setContentView(scroll);
    }

    private void showLibrary() {
        bookIndex = -1;
        quiz = null;
        unit = 0;
        LinearLayout home = column();
        home.setBackgroundColor(BACKGROUND);
        home.setPadding(dp(20), dp(28), dp(20), dp(20));
        setContentView(home);
        label(home, getString(R.string.app_name), 28, TEXT, true, 0);
        label(home, "문법 학습과 선택 시험", 15, MUTED, false, 6);
        LinearLayout tabs = new LinearLayout(this);
        add(home, tabs, 12);
        Button[] tabButtons = {new Button(this), new Button(this)};
        HomeSlides slides = new HomeSlides(this, page -> {
            homePage = page;
            for (int i = 0; i < tabButtons.length; i++) {
                boolean active = i == page;
                tabButtons[i].setSelected(active);
                tabButtons[i].setTextColor(active ? DARK_PURPLE : MUTED);
                tabButtons[i].setBackground(active ? shape(0xfff3e3ff, 18, PURPLE)
                        : shape(BACKGROUND, 18, BACKGROUND));
            }
        });
        String[] names = {"문법집", "문제집"};
        for (int i = 0; i < names.length; i++) {
            int page = i;
            Button tab = tabButtons[i];
            tab.setText(names[i]);
            tab.setTextSize(16);
            tab.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            tab.setStateListAnimator(null);
            tab.setOnClickListener(view -> slides.select(page, true));
            tabs.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        LinearLayout.LayoutParams pages = new LinearLayout.LayoutParams(-1, 0, 1);
        pages.topMargin = dp(10);
        home.addView(slides, pages);

        LinearLayout grammar = page(slides);
        for (int number = 1; number <= 10; number++) {
            int selectedUnit = number;
            try (BufferedReader reader = openUnit(number)) {
                libraryCard(grammar, "Unit " + number, reader.readLine(), () -> showUnit(selectedUnit));
            } catch (IOException error) {
                label(grammar, "Unit " + number + " 자료를 열 수 없습니다.", 15, MUTED, false, 10);
            }
        }

        FrameLayout workbookSlide = new FrameLayout(this);
        slides.addView(workbookSlide);
        LinearLayout workbooks = page(workbookSlide);
        workbooks.setPadding(0, 0, 0, dp(80));
        if (books.length() == 0) {
            LinearLayout empty = card(workbooks, 8);
            label(empty, importing ? "문제집을 불러오는 중…" : "아직 등록된 문제집이 없습니다",
                    17, TEXT, true, 0);
            label(empty, "오른쪽 아래 + 버튼으로 Excel 문제집을 추가하세요.", 15, MUTED, false, 8);
        }
        for (int i = 0; i < books.length(); i++) {
            int selected = i;
            JSONObject book = books.optJSONObject(i);
            JSONArray questions = book.optJSONArray("questions");
            libraryCard(workbooks, book.optString("name"), questions.length() + "문제 · 선택 시험",
                    () -> showDays(selected));
        }
        action(workbooks, "Excel 양식 보기", DARK_PURPLE, BACKGROUND, 8, this::showFormat);
        ImageButton importButton = new ImageButton(this);
        importButton.setBackgroundResource(R.drawable.bg_fab_primary);
        importButton.setImageResource(R.drawable.ic_add_book);
        importButton.setColorFilter(WHITE);
        importButton.setContentDescription("Excel 문제집 불러오기");
        importButton.setElevation(dp(6));
        importButton.setEnabled(!importing);
        importButton.setOnClickListener(view -> pickFile());
        FrameLayout.LayoutParams fab = new FrameLayout.LayoutParams(dp(62), dp(62), Gravity.BOTTOM | Gravity.END);
        fab.setMargins(dp(12), dp(12), dp(12), dp(12));
        workbookSlide.addView(importButton, fab);
        slides.select(homePage, false);
    }

    private LinearLayout page(ViewGroup parent) {
        ScrollView list = new ScrollView(this);
        LinearLayout content = column();
        list.addView(content);
        parent.addView(list, new FrameLayout.LayoutParams(-1, -1));
        return content;
    }

    private void libraryCard(LinearLayout parent, String title, String subtitle, Runnable callback) {
        LinearLayout entry = card(parent, 10);
        entry.setBackground(new RippleDrawable(ColorStateList.valueOf(0x249d00ff),
                getDrawable(R.drawable.bg_card), null));
        label(entry, title, 20, TEXT, true, 0);
        label(entry, subtitle, 15, MUTED, false, 8);
        entry.setFocusable(true);
        entry.setOnClickListener(view -> callback.run());
    }

    private BufferedReader openUnit(int number) throws IOException {
        String name = (number < 10 ? "0" : "") + number + ".txt";
        return new BufferedReader(new InputStreamReader(getAssets().open("grammar/" + name), StandardCharsets.UTF_8));
    }

    private void showUnit(int number) {
        unit = number;
        screen();
        topBar("Unit " + number, this::showLibrary);
        try (BufferedReader reader = openUnit(number)) {
            label(body, reader.readLine(), 24, TEXT, true, 14);
            StringBuilder section = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) addGrammarSection(section);
                else section.append(line).append('\n');
            }
            addGrammarSection(section);
        } catch (IOException error) {
            label(body, "문법 자료를 열 수 없습니다.", 15, MUTED, false, 12);
        }
    }

    private void addGrammarSection(StringBuilder section) {
        if (section.length() == 0) return;
        String[] parts = section.toString().trim().split("\\n", 2);
        LinearLayout block = card(10);
        boolean heading = parts.length == 2 && parts[0].matches("^(?:[0-9]+\\..*|UNIT [0-9]+ .*)$");
        if (heading) {
            label(block, parts[0], 17, TEXT, true, 0);
            TextView copy = label(block, parts[1], 15, TEXT, false, 8);
            copy.setLineSpacing(dp(4), 1f);
            copy.setTextIsSelectable(true);
        } else {
            TextView copy = label(block, section.toString().trim(), 15, TEXT, false, 0);
            copy.setLineSpacing(dp(4), 1f);
            copy.setTextIsSelectable(true);
        }
        section.setLength(0);
    }

    private void showFormat() {
        new AlertDialog.Builder(this).setTitle("Excel 문제집 양식")
                .setMessage("첫 번째 시트의 첫 행에 아래 열을 순서대로 입력하세요.\n\n"
                        + XlsxQuestions.FORMAT
                        + "\n\n정답은 1~4로 입력하세요. 해설 칸은 비워도 됩니다. Day에는 1 또는 Day 1처럼 입력할 수 있습니다.\n"
                        + "지원 파일 형식은 .xlsx입니다.")
                .setPositiveButton("확인", null).show();
    }

    private void pickFile() {
        if (importing) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        startActivityForResult(intent, PICK_FILE);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_FILE || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        importing = true;
        showLibrary();
        new Thread(() -> importFile(uri), "excel-import").start();
    }

    private void importFile(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalArgumentException("파일을 열 수 없습니다.");
            JSONObject book = new JSONObject().put("name", fileName(uri))
                    .put("questions", XlsxQuestions.read(input));
            JSONArray updated = new JSONArray(storage.getString("books", "[]")).put(book);
            if (!storage.edit().putString("books", updated.toString()).commit()) {
                throw new IllegalArgumentException("문제집을 저장할 수 없습니다.");
            }
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                importing = false;
                books = updated;
                showDays(books.length() - 1);
            });
        } catch (Exception error) {
            String message = error instanceof IllegalArgumentException
                    ? error.getMessage() : "파일을 읽을 수 없습니다. Excel에서 .xlsx 형식으로 저장한 뒤 다시 시도하세요.";
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                importing = false;
                showLibrary();
                new AlertDialog.Builder(this).setTitle("문제집을 불러올 수 없습니다")
                        .setMessage(message).setPositiveButton("확인", null).show();
            });
        }
    }

    private String fileName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.trim().isEmpty()) return name.replaceFirst("(?i)\\.xlsx$", "");
            }
        }
        return "Excel 문제집";
    }

    private JSONArray bookQuestions() {
        return books.optJSONObject(bookIndex).optJSONArray("questions");
    }

    private void showDays(int selected) {
        bookIndex = selected;
        quiz = null;
        screen();
        topBar("선택 시험", this::showLibrary);
        label(body, books.optJSONObject(bookIndex).optString("name"), 15, MUTED, false, 6);
        Map<String, Integer> counts = new LinkedHashMap<>();
        JSONArray questions = bookQuestions();
        for (int i = 0; i < questions.length(); i++) {
            String key = questions.optJSONObject(i).optString("day");
            Integer count = counts.get(key);
            counts.put(key, count == null ? 1 : count + 1);
        }
        LinearLayout range = card(22);
        label(range, "시험 범위", 20, TEXT, true, 0);
        Map<String, CheckBox> selection = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            CheckBox check = new CheckBox(this);
            check.setText(getString(R.string.day_question_count, dayName(entry.getKey()), entry.getValue()));
            check.setMinHeight(dp(48));
            check.setChecked(true);
            selection.put(entry.getKey(), check);
            add(range, check, 0);
        }
        LinearLayout options = card(14);
        label(options, "최대 문제 수", 20, TEXT, true, 0);
        EditText limit = new EditText(this);
        limit.setSingleLine(true);
        limit.setInputType(InputType.TYPE_CLASS_NUMBER);
        limit.setHint("비워 두면 선택한 범위의 모든 문제");
        add(options, limit, 8);
        TextView available = label(options, "", 15, MUTED, false, 8);
        Runnable updateCount = () -> {
            int count = 0;
            for (Map.Entry<String, CheckBox> entry : selection.entrySet()) {
                if (entry.getValue().isChecked()) count += counts.get(entry.getKey());
            }
            available.setText(getString(R.string.available_questions, count));
        };
        for (CheckBox check : selection.values()) check.setOnCheckedChangeListener((view, checked) -> updateCount.run());
        updateCount.run();
        action(body, "시험 시작", WHITE, PURPLE, 20, () -> {
            int maximum = questions.length();
            String value = limit.getText().toString().trim();
            if (!value.isEmpty()) {
                try {
                    maximum = Integer.parseInt(value);
                    if (maximum < 1) throw new NumberFormatException();
                } catch (NumberFormatException invalid) {
                    limit.setError("1 이상의 숫자를 입력하세요.");
                    return;
                }
            }
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < questions.length() && order.size() < maximum; i++) {
                String key = questions.optJSONObject(i).optString("day");
                if (selection.get(key).isChecked()) order.add(i);
            }
            if (order.isEmpty()) {
                new AlertDialog.Builder(this).setMessage("시험 범위를 하나 이상 선택하세요.")
                        .setPositiveButton("확인", null).show();
                return;
            }
            quiz = new int[order.size()];
            for (int i = 0; i < order.size(); i++) quiz[i] = order.get(i);
            startQuiz();
        });
    }

    private String dayName(String value) {
        return value.matches("[0-9]+") ? "Day " + value : value;
    }

    private void startQuiz() {
        index = 0;
        picked = -1;
        correct = 0;
        showQuestion();
    }

    private void showQuestion() {
        screen();
        topBar((index + 1) + " / " + quiz.length, this::confirmExit);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(quiz.length);
        progress.setProgress(index + 1);
        progress.setProgressTintList(ColorStateList.valueOf(PURPLE));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(-1, dp(6));
        bar.topMargin = dp(12);
        body.addView(progress, bar);

        JSONObject question = bookQuestions().optJSONObject(quiz[index]);
        int answer = question.optInt("answer");
        TextView dayLabel = label(body, dayName(question.optString("day")), 15, DARK_PURPLE, false, 18);
        dayLabel.setBackgroundResource(R.drawable.bg_pill_primary);
        LinearLayout prompt = card(10);
        prompt.setGravity(Gravity.CENTER);
        prompt.setMinimumHeight(dp(152));
        TextView promptText = label(prompt, question.optString("prompt"), 26, TEXT, true, 0);
        promptText.setGravity(Gravity.CENTER);
        JSONArray choices = question.optJSONArray("choices");
        for (int i = 0; i < choices.length(); i++) {
            int choice = i;
            boolean right = picked >= 0 && choice == answer;
            boolean wrong = picked == choice && choice != answer;
            String suffix = right ? "  ·  정답" : wrong ? "  ·  내 답" : "";
            Runnable select = picked < 0 ? () -> {
                if (picked >= 0) return;
                picked = choice;
                if (choice == answer) correct++;
                int position = scroll.getScrollY();
                showQuestion();
                scroll.post(() -> scroll.scrollTo(0, position));
            } : null;
            Button option = action(body, "ABCD".charAt(choice) + "    " + choices.optString(choice) + suffix,
                    right ? GREEN : wrong ? RED : TEXT, right ? PALE_GREEN : wrong ? PALE_RED : WHITE,
                    choice == 0 ? 12 : 8, select);
            option.setMinHeight(dp(56));
            if (select != null) option.setBackgroundResource(R.drawable.bg_choice_default);
        }
        if (picked >= 0) {
            LinearLayout feedback = card(12);
            label(feedback, picked == answer ? "정답입니다" : "오답입니다 · 정답 " + "ABCD".charAt(answer),
                    18, picked == answer ? GREEN : RED, true, 0);
            JSONArray explanations = question.optJSONArray("explanations");
            boolean hasExplanation = false;
            for (int i = 0; i < explanations.length(); i++) {
                String explanation = explanations.optString(i);
                if (explanation.isEmpty()) continue;
                if (!hasExplanation) label(feedback, "선지별 해설", 15, TEXT, true, 10);
                hasExplanation = true;
                label(feedback, "ABCD".charAt(i) + "   " + explanation,
                        15, i == answer ? GREEN : MUTED, false, 7);
            }
            action(body, index + 1 == quiz.length ? "결과 보기" : "다음 문제",
                    WHITE, PURPLE, 12, () -> {
                        index++;
                        picked = -1;
                        if (index == quiz.length) showResult();
                        else showQuestion();
                    });
        }
    }

    private void showResult() {
        screen();
        topBar("선택 시험 결과", () -> showDays(bookIndex));
        LinearLayout result = card(16);
        label(result, "정답 " + correct + " / " + quiz.length, 24, DARK_PURPLE, true, 0);
        action(body, "다시 풀기", WHITE, PURPLE, 14, this::startQuiz);
        action(body, "시험 설정", TEXT, WHITE, 10, () -> showDays(bookIndex));
    }

    private void confirmExit() {
        new AlertDialog.Builder(this).setMessage("진행 중인 시험을 종료할까요?")
                .setNegativeButton("계속 풀기", null)
                .setPositiveButton("종료", (dialog, which) -> showDays(bookIndex)).show();
    }

    @Override public void onBackPressed() {
        if (quiz != null && index < quiz.length) confirmExit();
        else if (quiz != null) showDays(bookIndex);
        else if (bookIndex >= 0 || unit > 0) showLibrary();
        else super.onBackPressed();
    }

    private LinearLayout card(int top) {
        return card(body, top);
    }

    private LinearLayout card(LinearLayout parent, int top) {
        LinearLayout card = column();
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        add(parent, card, top);
        return card;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private void topBar(String title, Runnable back) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton button = new ImageButton(this);
        button.setImageResource(R.drawable.ic_arrow_back);
        button.setBackgroundResource(R.drawable.bg_icon_button);
        button.setContentDescription("뒤로");
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        button.setOnClickListener(view -> back.run());
        header.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextColor(TEXT);
        text.setTextSize(20);
        text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.leftMargin = dp(12);
        header.addView(text, params);
        add(body, header, 0);
    }

    private TextView label(LinearLayout parent, String value, int size, int color, boolean bold, int top) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        add(parent, text, top);
        return text;
    }

    private Button action(LinearLayout parent, String value, int text, int fill, int top, Runnable callback) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextColor(text);
        button.setTextSize(16);
        button.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
        button.setMinimumHeight(dp(52));
        button.setPadding(dp(14), dp(10), dp(14), dp(10));
        button.setStateListAnimator(null);
        GradientDrawable background = shape(fill, 18, fill == WHITE ? BORDER : fill);
        if (callback == null) {
            button.setBackground(background);
            button.setClickable(false);
        } else {
            if (fill == PURPLE) {
                button.setBackgroundResource(R.drawable.bg_button_primary);
                button.setGravity(Gravity.CENTER);
                button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            } else {
                button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x309d00ff), background, null));
            }
            button.setOnClickListener(view -> callback.run());
        }
        add(parent, button, top);
        return button;
    }

    private GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(fill);
        result.setCornerRadius(dp(radius));
        result.setStroke(dp(1), stroke);
        return result;
    }

    private void add(LinearLayout parent, android.view.View view, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        parent.addView(view, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
