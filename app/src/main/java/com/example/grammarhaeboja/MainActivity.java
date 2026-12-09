package com.example.grammarhaeboja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private static final int UPDATE_FILE = 2;
    private static final String[] LANGUAGE_CODES = {"ko", "en", "fr", "es", "vi", "ja", "zh"};
    private static final String[] LANGUAGE_NAMES = {"한국어", "English", "Français", "Español", "Tiếng Việt", "日本語", "简体中文"};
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
    private JSONObject sampleBook;
    private LinearLayout body;
    private ScrollView scroll;
    private int bookIndex = -1;
    private int homePage;
    private int unit;
    private int[] quiz;
    private int index;
    private int picked = -1;
    private int correct;
    private int[] answers;
    private int secondsPerQuestion;
    private long deadline;
    private CountDownTimer timer;
    private boolean importing;
    private boolean selecting;
    private String activeFolder;
    private boolean favoritesOnly;
    private final Set<Integer> selection = new LinkedHashSet<>();
    private String query = "";
    private LinearLayout workbookList;
    private LinearLayout bulkActions;
    private int updateBook = -1;
    private String activeGrammarFolder;
    private JSONObject unitFolders;

    @Override protected void attachBaseContext(Context base) {
        String code = base.getSharedPreferences("question-books", MODE_PRIVATE).getString("uiLanguage", "ko");
        Locale locale = new Locale(code);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(configuration));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        storage = getSharedPreferences("question-books", MODE_PRIVATE);
        try {
            books = new JSONArray(storage.getString("books", "[]"));
        } catch (JSONException error) {
            books = new JSONArray();
        }
        sampleBook = loadSampleBook();
        try {
            unitFolders = new JSONObject(storage.getString("unitFolders", "{}"));
        } catch (JSONException invalid) {
            unitFolders = new JSONObject();
        }
        if (state != null) {
            bookIndex = state.getInt("book", -1);
            if (bookIndex >= bookCount()) bookIndex = -1;
            homePage = state.getInt("homePage");
            unit = state.getInt("unit");
            updateBook = state.getInt("updateBook", -1);
            activeFolder = state.getString("folder");
            activeGrammarFolder = state.getString("grammarFolder");
            favoritesOnly = state.getBoolean("favorites");
            quiz = bookIndex < 0 ? null : state.getIntArray("quiz");
            if (quiz != null) {
                index = state.getInt("index");
                picked = state.getInt("picked", -1);
                correct = state.getInt("correct");
                secondsPerQuestion = state.getInt("secondsPerQuestion");
                deadline = state.getLong("deadline");
                answers = state.getIntArray("answers");
                if (answers == null) {
                    answers = new int[quiz.length];
                    java.util.Arrays.fill(answers, -1);
                }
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
        state.putInt("updateBook", updateBook);
        state.putString("folder", activeFolder);
        state.putString("grammarFolder", activeGrammarFolder);
        state.putBoolean("favorites", favoritesOnly);
        state.putIntArray("quiz", quiz);
        state.putInt("index", index);
        state.putInt("picked", picked);
        state.putInt("correct", correct);
        state.putIntArray("answers", answers);
        state.putInt("secondsPerQuestion", secondsPerQuestion);
        state.putLong("deadline", deadline);
    }

    private void screen() {
        stopTimer();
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
        label(home, getString(R.string.in_app_name), 28, TEXT, true, 0);
        label(home, getString(R.string.home_subtitle), 15, MUTED, false, 6);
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
        String[] names = {getString(R.string.workbooks), getString(R.string.grammar_books)};
        for (int i = 0; i < names.length; i++) {
            int page = i;
            Button tab = tabButtons[i];
            tab.setText(names[i]);
            tab.setAllCaps(false);
            tab.setTextSize(16);
            tab.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            tab.setStateListAnimator(null);
            tab.setOnClickListener(view -> slides.select(page, true));
            tabs.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        LinearLayout.LayoutParams pages = new LinearLayout.LayoutParams(-1, 0, 1);
        pages.topMargin = dp(10);
        home.addView(slides, pages);

        FrameLayout workbookSlide = new FrameLayout(this);
        slides.addView(workbookSlide);
        FrameLayout grammarSlide = new FrameLayout(this);
        slides.addView(grammarSlide);
        setupGrammarSlide(grammarSlide);
        setupWorkbookSlide(workbookSlide);
        slides.select(homePage, false);
    }

    private void setupGrammarSlide(FrameLayout slide) {
        LinearLayout panel = column();
        slide.addView(panel, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout header = new LinearLayout(this);
        add(panel, header, 4);
        toolbarButton(header, "☰", this::showGrammarFolders).setContentDescription(getString(R.string.manage_folders));
        TextView title = new TextView(this);
        title.setText(activeGrammarFolder == null ? getString(R.string.grammar_books)
                : activeGrammarFolder.isEmpty() ? getString(R.string.default_folder) : activeGrammarFolder);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        ScrollView grammarScroll = new ScrollView(this);
        panel.addView(grammarScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout grammar = column();
        grammarScroll.addView(grammar);
        for (int number = 1; number <= 10; number++) {
            int selectedUnit = number;
            String folder = unitFolders.optString(String.valueOf(number));
            if (activeGrammarFolder != null && !activeGrammarFolder.equals(folder)) continue;
            try (BufferedReader reader = openUnit(number)) {
                String subtitle = reader.readLine();
                if (!folder.isEmpty()) subtitle += " · " + folder;
                LinearLayout card = libraryCard(grammar, "Unit " + number, subtitle, () -> showUnit(selectedUnit));
                card.setOnLongClickListener(view -> {
                    moveUnit(selectedUnit, this::showLibrary);
                    return true;
                });
            } catch (IOException error) {
                label(grammar, "Unit " + number + " · " + getString(R.string.grammar_unavailable), 15, MUTED, false, 10);
            }
        }
        if (grammar.getChildCount() == 0) label(card(grammar, 8), getString(R.string.no_results), 16, MUTED, false, 0);
    }

    private List<String> grammarFolders() {
        List<String> folders = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(storage.getString("grammarFolders", "[]"));
            for (int i = 0; i < saved.length(); i++) folders.add(saved.getString(i));
        } catch (JSONException invalid) {
            android.util.Log.w("GrammarHaeBoJa", "Unable to load grammar folders", invalid);
        }
        Collections.sort(folders, NaturalNameOrder::compare);
        return folders;
    }

    private void showGrammarFolders() {
        List<String> folders = grammarFolders();
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.grammar_books));
        names.add(getString(R.string.default_folder));
        names.addAll(folders);
        names.add(getString(R.string.new_folder));
        names.add(getString(R.string.manage_folders));
        new AlertDialog.Builder(this).setItems(names.toArray(new String[0]), (dialog, index) -> {
            if (index == folders.size() + 2) editGrammarFolder(null);
            else if (index == folders.size() + 3) manageGrammarFolders();
            else {
                activeGrammarFolder = index == 0 ? null : index == 1 ? "" : folders.get(index - 2);
                showLibrary();
            }
        }).show();
    }

    private void manageGrammarFolders() {
        List<String> folders = grammarFolders();
        new AlertDialog.Builder(this).setTitle(R.string.manage_folders)
                .setItems(folders.toArray(new String[0]), (dialog, index) -> {
                    String folder = folders.get(index);
                    new AlertDialog.Builder(this).setTitle(folder)
                            .setItems(new String[]{getString(R.string.rename_folder), getString(R.string.delete_folder)},
                                    (options, choice) -> {
                                        if (choice == 0) editGrammarFolder(folder);
                                        else new AlertDialog.Builder(this).setTitle(R.string.delete_folder)
                                                .setNegativeButton(R.string.cancel_item, null)
                                                .setPositiveButton(R.string.delete_item, (confirmed, button) ->
                                                        saveGrammarFolder(folder, null)).show();
                                    }).show();
                }).setPositiveButton(R.string.new_folder, (dialog, button) -> editGrammarFolder(null))
                .setNegativeButton(R.string.cancel_item, null).show();
    }

    private void editGrammarFolder(String previous) {
        nameDialog(previous == null ? R.string.new_folder : R.string.rename_folder, previous, name -> {
            if (name.equals(previous)) return;
            if (grammarFolders().contains(name)) {
                new AlertDialog.Builder(this).setMessage(R.string.folder_exists)
                        .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            saveGrammarFolder(previous, name);
        });
    }

    private void saveGrammarFolder(String previous, String name) {
        List<String> folders = grammarFolders();
        if (previous != null) {
            folders.remove(previous);
            for (int number = 1; number <= 10; number++) {
                String key = String.valueOf(number);
                if (previous.equals(unitFolders.optString(key))) {
                    if (name == null) unitFolders.remove(key);
                    else put(unitFolders, key, name);
                }
            }
            if (previous.equals(activeGrammarFolder)) activeGrammarFolder = name;
        }
        if (name != null) folders.add(name);
        storage.edit().putString("grammarFolders", new JSONArray(folders).toString())
                .putString("unitFolders", unitFolders.toString()).apply();
        showLibrary();
    }

    private void moveUnit(int number, Runnable afterMove) {
        List<String> folders = grammarFolders();
        List<String> names = new ArrayList<>(folders);
        names.add(0, getString(R.string.default_folder));
        new AlertDialog.Builder(this).setTitle(R.string.move_folder)
                .setItems(names.toArray(new String[0]), (dialog, index) -> {
                    String key = String.valueOf(number);
                    if (index == 0) unitFolders.remove(key);
                    else put(unitFolders, key, folders.get(index - 1));
                    storage.edit().putString("unitFolders", unitFolders.toString()).apply();
                    afterMove.run();
                }).setNegativeButton(R.string.cancel_item, null).show();
    }

    private void setupWorkbookSlide(FrameLayout workbookSlide) {
        LinearLayout shell = column();
        workbookSlide.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout header = new LinearLayout(this);
        add(shell, header, 4);
        toolbarButton(header, "☰", this::showLibraryMenu).setContentDescription(getString(R.string.manage_folders));
        String current = favoritesOnly ? getString(R.string.favorites)
                : activeFolder == null ? getString(R.string.all_books)
                : activeFolder.isEmpty() ? getString(R.string.default_folder) : activeFolder;
        TextView folder = new TextView(this);
        folder.setText(current);
        folder.setTextSize(18);
        folder.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        folder.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(folder, new LinearLayout.LayoutParams(0, dp(48), 1));
        toolbarButton(header, getString(selecting ? R.string.cancel_selection : R.string.select_items), () -> {
            selecting = !selecting;
            selection.clear();
            showLibrary();
        }).setEnabled(!importing);
        EditText search = new EditText(this);
        search.setHint(R.string.search_books);
        search.setText(query);
        search.setSingleLine(true);
        add(shell, search, 2);
        HorizontalScrollView horizontal = new HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(false);
        bulkActions = new LinearLayout(this);
        horizontal.addView(bulkActions);
        if (selecting) add(shell, horizontal, 0);
        ScrollView scrollList = new ScrollView(this);
        shell.addView(scrollList, new LinearLayout.LayoutParams(-1, 0, 1));
        workbookList = column();
        workbookList.setPadding(0, 0, 0, dp(80));
        scrollList.addView(workbookList);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
                selection.retainAll(visibleBooks());
                renderWorkbooks();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        shell.setFocusableInTouchMode(true);
        shell.requestFocus();
        renderWorkbooks();
        ImageButton importButton = new ImageButton(this);
        importButton.setBackgroundResource(R.drawable.bg_fab_primary);
        importButton.setImageResource(R.drawable.ic_add_book);
        importButton.setColorFilter(WHITE);
        importButton.setContentDescription(getString(R.string.excel_import));
        importButton.setElevation(dp(6));
        importButton.setEnabled(!importing);
        importButton.setOnClickListener(view -> showAddOptions());
        FrameLayout.LayoutParams fab = new FrameLayout.LayoutParams(dp(62), dp(62), Gravity.BOTTOM | Gravity.END);
        fab.setMargins(dp(12), dp(12), dp(12), dp(12));
        if (!selecting) workbookSlide.addView(importButton, fab);
    }

    private LinearLayout page(ViewGroup parent) {
        ScrollView list = new ScrollView(this);
        LinearLayout content = column();
        list.addView(content);
        parent.addView(list, new FrameLayout.LayoutParams(-1, -1));
        return content;
    }

    private Button toolbarButton(LinearLayout row, String title, Runnable callback) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setAllCaps(false);
        button.setText(title);
        button.setTextColor(DARK_PURPLE);
        button.setOnClickListener(view -> callback.run());
        row.addView(button, new LinearLayout.LayoutParams(-2, dp(48)));
        return button;
    }

    private List<Integer> visibleBooks() {
        List<Integer> result = new ArrayList<>();
        String needle = query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < bookCount(); i++) {
            JSONObject book = bookAt(i);
            if (favoritesOnly && !book.optBoolean("favorite")) continue;
            if (!favoritesOnly && activeFolder != null && !activeFolder.equals(book.optString("folder"))) continue;
            if (book.optString("name").toLowerCase(Locale.ROOT).contains(needle)) result.add(i);
        }
        int sort = storage.getInt("bookSort", 2);
        Collections.sort(result, (left, right) -> {
            if (left.equals(right)) return 0;
            JSONObject a = bookAt(left);
            JSONObject b = bookAt(right);
            long pinA = a.optLong("pin");
            long pinB = b.optLong("pin");
            if (pinA != pinB && (pinA != 0 || pinB != 0)) {
                if (pinA == 0) return 1;
                if (pinB == 0) return -1;
                return Long.compare(pinA, pinB);
            }
            if (left == books.length()) return 1;
            if (right == books.length()) return -1;
            if (sort < 2) {
                int order = NaturalNameOrder.compare(a.optString("name"), b.optString("name"));
                return sort == 0 ? order : -order;
            }
            return sort == 2 ? Integer.compare(right, left) : Integer.compare(left, right);
        });
        return result;
    }

    private void renderWorkbooks() {
        workbookList.removeAllViews();
        bulkActions.removeAllViews();
        List<Integer> visible = visibleBooks();
        if (selecting) {
            toolbarButton(bulkActions, getString(R.string.select_all), () -> {
                List<Integer> editable = new ArrayList<>(visible);
                editable.remove(Integer.valueOf(books.length()));
                if (selection.containsAll(editable)) selection.clear();
                else selection.addAll(editable);
                renderWorkbooks();
            });
            if (!selection.isEmpty()) {
                boolean allFavorite = true;
                boolean allPinned = true;
                for (int position : selection) {
                    allFavorite &= bookAt(position).optBoolean("favorite");
                    allPinned &= bookAt(position).optLong("pin") > 0;
                }
                boolean removeFavorite = allFavorite;
                boolean removePin = allPinned;
                toolbarButton(bulkActions, getString(R.string.move_folder), this::chooseMoveFolder);
                toolbarButton(bulkActions, getString(removeFavorite ? R.string.remove_favorites : R.string.favorites),
                        () -> setSelectedProperty("favorite", !removeFavorite));
                toolbarButton(bulkActions, getString(removePin ? R.string.unpin_items : R.string.pin_items),
                        () -> setSelectedPins(removePin));
                if (selection.size() == 1) {
                    int chosen = selection.iterator().next();
                    toolbarButton(bulkActions, getString(R.string.rename_item), () -> renameBook(chosen));
                }
                toolbarButton(bulkActions, getString(R.string.delete_item), this::confirmDeleteBooks);
            }
        }
        if (visible.isEmpty() || importing) {
            label(card(workbookList, 8), getString(importing ? R.string.loading_books : R.string.no_results),
                    16, MUTED, false, 0);
        }
        if (selecting) label(workbookList, getString(R.string.selected_count, selection.size()), 14, MUTED, false, 8);
        for (int position : visible) {
            JSONObject book = bookAt(position);
            String title = (book.optBoolean("favorite") ? "★ " : "")
                    + (book.optLong("pin") > 0 ? "↑ " : "") + book.optString("name");
            String stats = getString(R.string.book_count, book.optJSONArray("questions").length());
            if (!book.optString("folder").isEmpty()) stats += " · " + book.optString("folder");
            boolean editable = position < books.length() && !importing;
            LinearLayout entry = libraryCard(workbookList, title, stats, () -> {
                if (selecting && editable) toggleSelection(position);
                else if (!selecting && !importing) showDays(position);
            });
            if (selection.contains(position)) entry.setBackground(shape(0xfff3e3ff, 24, PURPLE));
            if (editable) entry.setOnLongClickListener(view -> {
                selecting = true;
                selection.add(position);
                showLibrary();
                return true;
            });
        }
        if (!selecting) action(workbookList, getString(R.string.excel_format), DARK_PURPLE, BACKGROUND, 8, this::showFormat);
    }

    private void toggleSelection(int position) {
        if (!selection.add(position)) selection.remove(position);
        renderWorkbooks();
    }

    private List<String> folders() {
        Set<String> names = new LinkedHashSet<>();
        try {
            JSONArray saved = new JSONArray(storage.getString("folders", "[]"));
            for (int i = 0; i < saved.length(); i++) names.add(saved.getString(i));
        } catch (JSONException invalid) {
            android.util.Log.w("GrammarHaeBoJa", "Unable to load folders", invalid);
        }
        for (int i = 0; i < books.length(); i++) {
            String folder = bookAt(i).optString("folder");
            if (!folder.isEmpty()) names.add(folder);
        }
        return new ArrayList<>(names);
    }

    private List<String> sortedFolders() {
        List<String> folders = folders();
        int sort = storage.getInt("folderSort", 0);
        if (sort < 2) Collections.sort(folders,
                (a, b) -> sort == 0 ? NaturalNameOrder.compare(a, b) : NaturalNameOrder.compare(b, a));
        else if (sort == 2) Collections.reverse(folders);
        return folders;
    }

    private void showLibraryMenu() {
        List<String> folders = sortedFolders();
        List<String> items = new ArrayList<>();
        items.add(getString(R.string.all_books));
        items.add(getString(R.string.default_folder));
        items.add(getString(R.string.favorites));
        items.addAll(folders);
        items.add(getString(R.string.new_folder));
        items.add(getString(R.string.manage_folders));
        items.add(getString(R.string.book_sort));
        items.add(getString(R.string.folder_sort));
        items.add(getString(R.string.language));
        new AlertDialog.Builder(this).setItems(items.toArray(new String[0]), (dialog, item) -> {
            int folderEnd = folders.size() + 3;
            if (item < folderEnd) {
                favoritesOnly = item == 2;
                activeFolder = item == 1 ? "" : item >= 3 ? folders.get(item - 3) : null;
                selection.clear();
                showLibrary();
            } else if (item == folderEnd && !importing) editFolder(null);
            else if (item == folderEnd + 1 && !importing) manageFolders();
            else if (item == folderEnd + 2) chooseSort(false);
            else if (item == folderEnd + 3) chooseSort(true);
            else if (item == folderEnd + 4 && !importing) chooseLanguage();
        }).show();
    }

    private void chooseSort(boolean folder) {
        String key = folder ? "folderSort" : "bookSort";
        int current = storage.getInt(key, folder ? 0 : 2);
        String[] labels = {getString(R.string.sort_az), getString(R.string.sort_za),
                getString(R.string.sort_created_new), getString(R.string.sort_created_old)};
        new AlertDialog.Builder(this).setTitle(folder ? R.string.folder_sort : R.string.book_sort)
                .setSingleChoiceItems(labels, current, (dialog, which) -> {
                    storage.edit().putInt(key, which).apply();
                    dialog.dismiss();
                    showLibrary();
                }).setNegativeButton(R.string.cancel_item, null).show();
    }

    private void chooseLanguage() {
        String active = storage.getString("uiLanguage", "ko");
        int index = java.util.Arrays.asList(LANGUAGE_CODES).indexOf(active);
        new AlertDialog.Builder(this).setTitle(R.string.language)
                .setSingleChoiceItems(LANGUAGE_NAMES, index, (dialog, which) -> {
                    storage.edit().putString("uiLanguage", LANGUAGE_CODES[which]).apply();
                    dialog.dismiss();
                    recreate();
                }).setNegativeButton(R.string.cancel_item, null).show();
    }

    private void manageFolders() {
        List<String> folders = sortedFolders();
        new AlertDialog.Builder(this).setTitle(R.string.manage_folders)
                .setItems(folders.toArray(new String[0]), (dialog, index) -> {
                    String folder = folders.get(index);
                    new AlertDialog.Builder(this).setTitle(folder)
                            .setItems(new String[]{getString(R.string.rename_folder), getString(R.string.delete_folder)},
                                    (options, action) -> {
                                        if (action == 0) editFolder(folder);
                                        else new AlertDialog.Builder(this).setTitle(R.string.delete_folder)
                                                .setMessage(R.string.keep_books)
                                                .setPositiveButton(R.string.delete_item,
                                                        (confirmed, button) -> changeFolder(folder, null))
                                                .setNegativeButton(R.string.cancel_item, null).show();
                                    }).show();
                }).setPositiveButton(R.string.new_folder, (dialog, button) -> editFolder(null))
                .setNegativeButton(R.string.cancel_item, null).show();
    }

    private interface NameAction { void save(String name); }

    private void nameDialog(int title, String initial, NameAction callback) {
        EditText input = new EditText(this);
        input.setText(initial);
        input.setSingleLine(true);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(input)
                .setPositiveButton(R.string.save_item, null)
                .setNegativeButton(R.string.cancel_item, null).create();
        dialog.setOnShowListener(view -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String value = input.getText().toString().trim();
            if (value.isEmpty()) { input.setError(getString(R.string.folder_prompt)); return; }
            callback.save(value);
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void editFolder(String previous) {
        nameDialog(previous == null ? R.string.new_folder : R.string.rename_folder, previous, name -> {
            if (name.equals(previous)) return;
            if (folders().contains(name)) {
                new AlertDialog.Builder(this).setMessage(R.string.folder_exists)
                        .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            changeFolder(previous, name);
        });
    }

    private void changeFolder(String previous, String replacement) {
        List<String> folders = folders();
        if (previous == null) folders.add(replacement);
        else {
            int index = folders.indexOf(previous);
            if (index >= 0) {
                if (replacement == null) folders.remove(index);
                else folders.set(index, replacement);
            }
            for (int position = 0; position < books.length(); position++) {
                JSONObject book = bookAt(position);
                if (previous.equals(book.optString("folder"))) put(book, "folder", replacement == null ? "" : replacement);
            }
            if (previous.equals(activeFolder)) activeFolder = replacement;
        }
        storage.edit().putString("folders", new JSONArray(folders).toString()).putString("books", books.toString()).apply();
        selection.clear();
        showLibrary();
    }

    private void chooseMoveFolder() {
        List<String> folders = sortedFolders();
        List<String> items = new ArrayList<>(folders);
        items.add(0, getString(R.string.default_folder));
        new AlertDialog.Builder(this).setTitle(R.string.move_folder)
                .setItems(items.toArray(new String[0]), (dialog, index) ->
                        setSelectedProperty("folder", index == 0 ? "" : folders.get(index - 1)))
                .setNegativeButton(R.string.cancel_item, null).show();
    }

    private void put(JSONObject book, String key, Object value) {
        try {
            book.put(key, value);
        } catch (JSONException invalid) {
            throw new IllegalStateException(invalid);
        }
    }

    private void saveLibrary() {
        storage.edit().putString("books", books.toString())
                .putString("folders", new JSONArray(folders()).toString()).apply();
    }

    private void finishBulkEdit() {
        saveLibrary();
        selection.clear();
        selecting = false;
        showLibrary();
    }

    private void setSelectedProperty(String key, Object value) {
        for (int position : selection) put(bookAt(position), key, value);
        finishBulkEdit();
    }

    private void setSelectedPins(boolean remove) {
        long lastPin = storage.getLong("pinSequence", 0);
        for (int position : selection) {
            JSONObject book = bookAt(position);
            if (remove) put(book, "pin", 0);
            else if (book.optLong("pin") == 0) put(book, "pin", ++lastPin);
        }
        storage.edit().putLong("pinSequence", lastPin).apply();
        finishBulkEdit();
    }

    private void renameBook(int position) {
        JSONObject book = bookAt(position);
        nameDialog(R.string.rename_item, book.optString("name"), name -> {
            put(book, "name", name);
            finishBulkEdit();
        });
    }

    private void confirmDeleteBooks() {
        new AlertDialog.Builder(this).setMessage(R.string.delete_books)
                .setNegativeButton(R.string.cancel_item, null)
                .setPositiveButton(R.string.delete_item, (dialog, button) -> {
                    List<Integer> descending = new ArrayList<>(selection);
                    Collections.sort(descending, Collections.reverseOrder());
                    for (int position : descending) books.remove(position);
                    finishBulkEdit();
                }).show();
    }

    private LinearLayout libraryCard(LinearLayout parent, String title, String subtitle, Runnable callback) {
        LinearLayout entry = card(parent, 10);
        entry.setBackground(new RippleDrawable(ColorStateList.valueOf(0x249d00ff),
                getDrawable(R.drawable.bg_card), null));
        label(entry, title, 20, TEXT, true, 0);
        label(entry, subtitle, 15, MUTED, false, 8);
        entry.setFocusable(true);
        entry.setOnClickListener(view -> callback.run());
        return entry;
    }

    private BufferedReader openUnit(int number) throws IOException {
        String name = (number < 10 ? "0" : "") + number + ".txt";
        return new BufferedReader(new InputStreamReader(getAssets().open("grammar/" + name), StandardCharsets.UTF_8));
    }

    private void showUnit(int number) {
        unit = number;
        screen();
        topBar("Unit " + number, this::showLibrary);
        action(body, getString(R.string.move_folder), DARK_PURPLE, WHITE, 6,
                () -> moveUnit(number, () -> showUnit(number)));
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
            label(body, getString(R.string.grammar_unavailable), 15, MUTED, false, 12);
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
        new AlertDialog.Builder(this).setTitle(R.string.excel_dialog_title)
                .setMessage(getString(R.string.excel_instructions, XlsxQuestions.FORMAT))
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private void showAddOptions() {
        new AlertDialog.Builder(this).setItems(new String[]{getString(R.string.excel_import),
                getString(R.string.new_book)}, (dialog, action) -> {
            if (action == 0) pickFile(PICK_FILE);
            else nameDialog(R.string.new_book, "", name -> {
                JSONObject book = new JSONObject();
                put(book, "name", name);
                put(book, "folder", activeFolder == null ? "" : activeFolder);
                put(book, "questions", new JSONArray());
                books.put(book);
                saveLibrary();
                showBookSettings(books.length() - 1);
            });
        }).show();
    }

    private void pickFile(int request) {
        if (importing) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        startActivityForResult(intent, request);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request != PICK_FILE && request != UPDATE_FILE)
                || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        int target = request == UPDATE_FILE ? updateBook : -1;
        updateBook = -1;
        importing = true;
        selecting = false;
        selection.clear();
        showLibrary();
        new Thread(() -> importFile(uri, target), "excel-import").start();
    }

    private void importFile(Uri uri, int target) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalArgumentException(getString(R.string.excel_open_failed));
            String name = fileName(uri);
            JSONArray questions = XlsxQuestions.read(input);
            runOnUiThread(() -> completeImport(name, questions, target));
        } catch (Exception error) {
            runOnUiThread(() -> importError(error));
        }
    }

    private void completeImport(String name, JSONArray questions, int target) {
        if (isDestroyed() || isFinishing()) return;
        importing = false;
        int previousCount = books.length();
        try {
            if (target >= 0) WorkbookImport.replace(books.getJSONObject(target), questions);
            else WorkbookImport.append(books, name, questions);
            saveLibrary();
        } catch (Exception error) {
            importError(error);
            return;
        }
        homePage = 0;
        favoritesOnly = false;
        query = "";
        if (target >= 0 || books.length() == previousCount + 1) {
            int position = target >= 0 ? target : previousCount;
            activeFolder = bookAt(position).optString("folder");
            showDays(position);
        } else {
            activeFolder = null;
            showLibrary();
        }
    }

    private void importError(Exception error) {
        if (isDestroyed() || isFinishing()) return;
        importing = false;
        showLibrary();
        String message = error instanceof IllegalArgumentException ? error.getMessage()
                : getString(R.string.excel_read_failed);
        new AlertDialog.Builder(this).setTitle(R.string.excel_import_failed)
                .setMessage(message).setPositiveButton(android.R.string.ok, null).show();
    }
    private String fileName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null && !name.trim().isEmpty()) return name.replaceFirst("(?i)\\.xlsx$", "");
            }
        }
        return getString(R.string.excel_book);
    }

    private JSONArray bookQuestions() {
        return bookAt(bookIndex).optJSONArray("questions");
    }

    private int bookCount() {
        return books.length() + (sampleBook == null ? 0 : 1);
    }

    private JSONObject bookAt(int position) {
        return position == books.length() ? sampleBook : books.optJSONObject(position);
    }

    private JSONObject loadSampleBook() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open("sample-book.json"), StandardCharsets.UTF_8))) {
            StringBuilder content = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) content.append(line);
            return new JSONObject(content.toString());
        } catch (IOException | JSONException error) {
            android.util.Log.w("GrammarHaeBoJa", "Unable to load sample workbook", error);
            return null;
        }
    }

    private void showDays(int selected) {
        bookIndex = selected;
        quiz = null;
        screen();
        topBar(getString(R.string.quiz_title), this::showLibrary);
        label(body, bookAt(bookIndex).optString("name"), 15, MUTED, false, 6);
        Map<String, Integer> counts = new LinkedHashMap<>();
        JSONArray questions = bookQuestions();
        for (int i = 0; i < questions.length(); i++) {
            String key = questions.optJSONObject(i).optString("day");
            Integer count = counts.get(key);
            counts.put(key, count == null ? 1 : count + 1);
        }
        LinearLayout range = card(22);
        label(range, getString(R.string.quiz_range), 20, TEXT, true, 0);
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
        label(options, getString(R.string.quiz_limit), 20, TEXT, true, 0);
        EditText limit = new EditText(this);
        limit.setSingleLine(true);
        limit.setInputType(InputType.TYPE_CLASS_NUMBER);
        limit.setHint(R.string.quiz_limit_hint);
        add(options, limit, 8);
        label(options, getString(R.string.minimum_wrong), 20, TEXT, true, 12);
        EditText minimumWrong = new EditText(this);
        minimumWrong.setSingleLine(true);
        minimumWrong.setInputType(InputType.TYPE_CLASS_NUMBER);
        minimumWrong.setHint("0");
        add(options, minimumWrong, 8);
        LinearLayout timing = card(14);
        label(timing, getString(R.string.quiz_time), 20, TEXT, true, 0);
        TextView timeValue = label(timing, getString(R.string.no_time_limit), 16, MUTED, false, 8);
        SeekBar time = new SeekBar(this);
        time.setMax(16);
        time.setProgressTintList(ColorStateList.valueOf(PURPLE));
        add(timing, time, 4);
        time.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                timeValue.setText(value == 0 ? getString(R.string.no_time_limit) : getString(R.string.time_seconds, value + 4));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        TextView available = label(options, "", 15, MUTED, false, 8);
        Runnable updateCount = () -> {
            int count = 0;
            int minimum = minimumIncorrect(minimumWrong);
            for (int i = 0; i < questions.length(); i++) {
                JSONObject question = questions.optJSONObject(i);
                if (minimum >= 0 && selection.get(question.optString("day")).isChecked()
                        && question.optInt("incorrect") >= minimum) count++;
            }
            available.setText(getString(R.string.available_questions, count));
        };
        for (CheckBox check : selection.values()) check.setOnCheckedChangeListener((view, checked) -> updateCount.run());
        minimumWrong.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { updateCount.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        updateCount.run();
        Button start = action(body, getString(R.string.quiz_start), WHITE, PURPLE, 20, () -> {
            int maximum = questions.length();
            String value = limit.getText().toString().trim();
            if (!value.isEmpty()) {
                try {
                    maximum = Integer.parseInt(value);
                    if (maximum < 1) throw new NumberFormatException();
                } catch (NumberFormatException invalid) {
                    limit.setError(getString(R.string.positive_required));
                    return;
                }
            }
            int minimum = minimumIncorrect(minimumWrong);
            if (minimum < 0) {
                minimumWrong.setError(getString(R.string.nonnegative_required));
                return;
            }
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < questions.length() && order.size() < maximum; i++) {
                JSONObject question = questions.optJSONObject(i);
                String key = question.optString("day");
                if (selection.get(key).isChecked() && question.optInt("incorrect") >= minimum) order.add(i);
            }
            if (order.isEmpty()) {
                new AlertDialog.Builder(this).setMessage(R.string.no_eligible)
                        .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            quiz = new int[order.size()];
            for (int i = 0; i < order.size(); i++) quiz[i] = order.get(i);
            secondsPerQuestion = time.getProgress() == 0 ? 0 : time.getProgress() + 4;
            startQuiz();
        });
        start.setEnabled(questions.length() > 0);
        if (selected < books.length()) {
            action(body, getString(R.string.book_settings), DARK_PURPLE, WHITE, 10,
                    () -> showBookSettings(selected));
        }
    }

    private int minimumIncorrect(EditText field) {
        String value = field.getText().toString().trim();
        try {
            return value.isEmpty() ? 0 : Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private void showBookSettings(int position) {
        bookIndex = position;
        quiz = null;
        screen();
        topBar(getString(R.string.book_settings), () -> showDays(position));
        JSONObject book = bookAt(position);
        label(body, book.optString("name"), 22, TEXT, true, 10);
        action(body, getString(R.string.rename_item), DARK_PURPLE, WHITE, 10, () ->
                nameDialog(R.string.rename_item, book.optString("name"), name -> {
                    put(book, "name", name);
                    saveLibrary();
                    showBookSettings(position);
                }));
        action(body, getString(R.string.update_book), DARK_PURPLE, WHITE, 8, () -> {
            updateBook = position;
            pickFile(UPDATE_FILE);
        });
        action(body, getString(R.string.add_question), WHITE, PURPLE, 8, () -> editQuestion(position, -1));
        JSONArray questions = bookQuestions();
        for (int i = 0; i < questions.length(); i++) {
            int entry = i;
            JSONObject question = questions.optJSONObject(i);
            libraryCard(body, question.optString("prompt"), dayName(question.optString("day"))
                    + " · " + getString(R.string.wrong_count, question.optInt("incorrect"))
                    + (question.optBoolean("learned") ? " · " + getString(R.string.learned) : ""),
                    () -> editQuestion(position, entry));
        }
    }

    private EditText editorField(String title, String value, boolean numeric) {
        label(body, title, 15, TEXT, true, 10);
        EditText field = new EditText(this);
        field.setText(value);
        field.setInputType(numeric ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        add(body, field, 0);
        return field;
    }

    private void editQuestion(int position, int entry) {
        screen();
        topBar(getString(entry < 0 ? R.string.add_question : R.string.edit_question), () -> showBookSettings(position));
        JSONArray questions = bookAt(position).optJSONArray("questions");
        JSONObject original = entry < 0 ? new JSONObject() : questions.optJSONObject(entry);
        EditText prompt = editorField(getString(R.string.prompt_label), original.optString("prompt"), false);
        EditText[] choices = new EditText[4];
        EditText[] explanations = new EditText[4];
        JSONArray oldChoices = original.optJSONArray("choices");
        JSONArray oldExplanations = original.optJSONArray("explanations");
        for (int i = 0; i < choices.length; i++) {
            choices[i] = editorField(getString(R.string.choice_number, i + 1), oldChoices == null ? "" : oldChoices.optString(i), false);
            explanations[i] = editorField(getString(R.string.explanation_number, i + 1), oldExplanations == null ? "" : oldExplanations.optString(i), false);
        }
        EditText answer = editorField(getString(R.string.answer_number), entry < 0 ? "" : String.valueOf(original.optInt("answer") + 1), true);
        EditText day = editorField("Day", original.optString("day", "1"), false);
        CheckBox learned = new CheckBox(this);
        learned.setText(R.string.learned);
        learned.setChecked(original.optBoolean("learned"));
        add(body, learned, 8);
        action(body, getString(R.string.save_item), WHITE, PURPLE, 8, () -> {
            String promptText = prompt.getText().toString().trim();
            if (promptText.isEmpty()) { prompt.setError(getString(R.string.prompt_required)); prompt.requestFocus(); return; }
            JSONArray choicesJson = new JSONArray();
            JSONArray explanationsJson = new JSONArray();
            for (int i = 0; i < choices.length; i++) {
                String value = choices[i].getText().toString().trim();
                if (value.isEmpty()) { choices[i].setError(getString(R.string.choice_required)); choices[i].requestFocus(); return; }
                choicesJson.put(value);
                explanationsJson.put(explanations[i].getText().toString().trim());
            }
            String answerText = answer.getText().toString().trim();
            if (!answerText.matches("[1-4]")) { answer.setError(getString(R.string.answer_required)); answer.requestFocus(); return; }
            String dayText = day.getText().toString().trim().replaceFirst("(?i)^day\\s*(?=[0-9]+$)", "");
            if (dayText.isEmpty()) { day.setError(getString(R.string.day_required)); day.requestFocus(); return; }
            put(original, "prompt", promptText);
            put(original, "choices", choicesJson);
            put(original, "explanations", explanationsJson);
            put(original, "answer", Integer.parseInt(answerText) - 1);
            put(original, "day", dayText);
            put(original, "learned", learned.isChecked());
            if (entry < 0) questions.put(original);
            saveLibrary();
            showBookSettings(position);
        });
        if (entry >= 0) action(body, getString(R.string.delete_item), RED, WHITE, 8, () ->
                new AlertDialog.Builder(this).setMessage(R.string.delete_question)
                        .setNegativeButton(R.string.cancel_item, null)
                        .setPositiveButton(R.string.delete_item, (dialog, button) -> {
                            questions.remove(entry);
                            saveLibrary();
                            showBookSettings(position);
                        }).show());
    }

    private String dayName(String value) {
        return value.matches("[0-9]+") ? "Day " + value : value;
    }

    private void startQuiz() {
        index = 0;
        picked = -1;
        correct = 0;
        deadline = 0;
        answers = new int[quiz.length];
        java.util.Arrays.fill(answers, -1);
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
        if (secondsPerQuestion > 0 && picked == -1) {
            if (deadline == 0) deadline = SystemClock.elapsedRealtime() + secondsPerQuestion * 1000L;
            TextView countdown = label(body, "", 15, DARK_PURPLE, true, 5);
            timer = new CountDownTimer(Math.max(1, deadline - SystemClock.elapsedRealtime()), 200) {
                @Override public void onTick(long millis) {
                    countdown.setText(getString(R.string.time_seconds, (millis + 999) / 1000));
                }
                @Override public void onFinish() { grade(-2); }
            }.start();
        }
        LinearLayout prompt = card(10);
        prompt.setGravity(Gravity.CENTER);
        prompt.setMinimumHeight(dp(152));
        TextView promptText = label(prompt, question.optString("prompt"), 26, TEXT, true, 0);
        promptText.setGravity(Gravity.CENTER);
        JSONArray choices = question.optJSONArray("choices");
        for (int i = 0; i < choices.length(); i++) {
            int choice = i;
            boolean right = picked != -1 && choice == answer;
            boolean wrong = picked == choice && choice != answer;
            String suffix = right || wrong ? "  ·  " + getString(right ? R.string.right_label : R.string.picked_label) : "";
            Runnable select = picked == -1 ? () -> grade(choice) : null;
            Button option = action(body, "ABCD".charAt(choice) + "    " + choices.optString(choice) + suffix,
                    right ? GREEN : wrong ? RED : TEXT, right ? PALE_GREEN : wrong ? PALE_RED : WHITE,
                    choice == 0 ? 12 : 8, select);
            option.setMinHeight(dp(56));
            if (select != null) option.setBackgroundResource(R.drawable.bg_choice_default);
        }
        if (picked != -1) {
            LinearLayout feedback = card(12);
            label(feedback, picked == answer ? getString(R.string.quiz_correct)
                            : getString(picked == -2 ? R.string.quiz_timeout : R.string.quiz_wrong, "ABCD".charAt(answer)),
                    18, picked == answer ? GREEN : RED, true, 0);
            JSONArray explanations = question.optJSONArray("explanations");
            boolean hasExplanation = false;
            for (int i = 0; i < explanations.length(); i++) {
                String explanation = explanations.optString(i);
                if (explanation.isEmpty()) continue;
                if (!hasExplanation) label(feedback, getString(R.string.explanations_label), 15, TEXT, true, 10);
                hasExplanation = true;
                label(feedback, "ABCD".charAt(i) + "   " + explanation,
                        15, i == answer ? GREEN : MUTED, false, 7);
            }
            action(body, getString(index + 1 == quiz.length ? R.string.quiz_results : R.string.quiz_next),
                    WHITE, PURPLE, 12, () -> {
                        index++;
                        picked = -1;
                        deadline = 0;
                        if (index == quiz.length) showResult();
                        else showQuestion();
                    });
        }
    }

    private void grade(int choice) {
        if (picked != -1 || quiz == null || index >= quiz.length) return;
        stopTimer();
        picked = choice;
        answers[index] = choice;
        JSONObject question = bookQuestions().optJSONObject(quiz[index]);
        boolean right = choice == question.optInt("answer");
        if (right) correct++;
        if (bookIndex < books.length()) {
            String counter = right ? "correct" : "incorrect";
            put(question, counter, question.optInt(counter) + 1);
            saveLibrary();
        }
        int position = scroll.getScrollY();
        showQuestion();
        scroll.post(() -> scroll.scrollTo(0, position));
    }

    private void stopTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (quiz != null && index < quiz.length && picked == -1 && secondsPerQuestion > 0 && timer == null) {
            showQuestion();
        }
    }

    @Override protected void onStop() {
        stopTimer();
        super.onStop();
    }

    private void showResult() {
        screen();
        topBar(getString(R.string.quiz_result_title), () -> showDays(bookIndex));
        LinearLayout result = card(16);
        label(result, getString(R.string.quiz_score, correct, quiz.length), 24, DARK_PURPLE, true, 0);
        action(body, getString(R.string.quiz_retry), WHITE, PURPLE, 14, this::startQuiz);
        action(body, getString(R.string.quiz_settings), TEXT, WHITE, 10, () -> showDays(bookIndex));
        for (int i = 0; i < quiz.length; i++) {
            JSONObject question = bookQuestions().optJSONObject(quiz[i]);
            int answer = question.optInt("answer");
            if (answers[i] == answer) continue;
            LinearLayout review = card(10);
            label(review, question.optString("prompt"), 16, TEXT, true, 0);
            JSONArray choices = question.optJSONArray("choices");
            label(review, getString(R.string.right_label) + " · " + choices.optString(answer), 15, GREEN, false, 6);
            if (answers[i] >= 0) label(review, getString(R.string.picked_label) + " · " + choices.optString(answers[i]), 15, RED, false, 4);
            String explanation = question.optJSONArray("explanations").optString(answer);
            if (!explanation.isEmpty()) label(review, explanation, 15, MUTED, false, 6);
        }
    }

    private void confirmExit() {
        new AlertDialog.Builder(this).setMessage(R.string.quiz_exit)
                .setNegativeButton(R.string.quiz_continue, null)
                .setPositiveButton(R.string.quiz_end, (dialog, which) -> showDays(bookIndex)).show();
    }

    @Override public void onBackPressed() {
        if (quiz != null && index < quiz.length) confirmExit();
        else if (quiz != null) showDays(bookIndex);
        else if (bookIndex >= 0 || unit > 0) showLibrary();
        else if (selecting) {
            selecting = false;
            selection.clear();
            showLibrary();
        } else super.onBackPressed();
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
        button.setContentDescription(getString(R.string.back));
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
