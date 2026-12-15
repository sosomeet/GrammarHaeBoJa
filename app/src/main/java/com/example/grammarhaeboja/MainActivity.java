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
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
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
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private static final int UNITS_PER_VOLUME = 10;
    private static final int UNIT_COUNT = 20;
    private static final int UPDATE_FILE = 2;
    private static final int QUIZ_TIME_STEP_SECONDS = 5;
    private static final int QUIZ_MAX_TIME_SECONDS = 60;
    private static final int[] QUIZ_CHOICE_IDS = {R.id.choice1, R.id.choice2, R.id.choice3, R.id.choice4};
    private static final String[] LANGUAGE_CODES = {"ko", "en", "fr", "es", "vi", "ja", "zh"};
    private static final String[] LANGUAGE_NAMES = {"한국어", "English", "Français", "Español", "Tiếng Việt", "日本語", "简体中文"};
    private static final int PURPLE = 0xff9d00ff;
    private static final int WHITE = Color.WHITE;
    private static final int BACKGROUND = 0xfff6f7f9;
    private static final int BORDER = 0xffe5e8eb;
    private static final int TEXT = 0xff111111;
    private static final int MUTED = 0xff586473;
    private static final int GREEN = 0xff11643e;
    private static final int RED = 0xff9f3030;

    private SharedPreferences storage;
    private JSONArray books;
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
    private boolean[] reversedGrades;
    private int[] choiceOrder;
    private int[] quizChoiceOrders;
    private static final int MARKED_WRONG = -3;
    private int secondsPerQuestion;
    private long deadline;
    private CountDownTimer timer;
    private boolean started;
    private AlertDialog quizExitDialog;
    private long quizSettingsOpenedAt;
    private boolean importing;
    private boolean selecting;
    private String activeFolder;
    private boolean favoritesOnly;
    private final Set<Integer> selection = new LinkedHashSet<>();
    private String query = "";
    private LinearLayout workbookList;
    private SelectionBar workbookSelectionBar;
    private int updateBook = -1;
    private boolean importScreen;
    private String importName = "";
    private String importFileName = "";
    private JSONArray importPreview;
    private JSONArray importArchive;
    private Uri importUri;
    private String activeGrammarFolder;
    private JSONObject unitFolders;
    private JSONObject unitFlags;
    private boolean grammarFavoritesOnly;
    private boolean grammarSelecting;
    private final Set<Integer> grammarSelection = new LinkedHashSet<>();
    private LinearLayout grammarList;
    private SelectionBar grammarSelectionBar;
    private FrameLayout drawerLayer;
    private LinearLayout drawerMenu;
    private String bookScreen = "quizSetup";
    private Runnable editorBack;
    private boolean searchOpen;

    @Override protected void attachBaseContext(Context base) {
        String code = base.getSharedPreferences("question-books", MODE_PRIVATE).getString("uiLanguage", "ko");
        Locale locale = new Locale(code);
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(configuration));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        View decor = getWindow().getDecorView();
        int barFlags = decor.getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) barFlags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else getWindow().setStatusBarColor(0xff242424);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) barFlags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else getWindow().setNavigationBarColor(0xff242424);
        decor.setSystemUiVisibility(barFlags);
        storage = getSharedPreferences("question-books", MODE_PRIVATE);
        try {
            books = new JSONArray(storage.getString("books", "[]"));
        } catch (JSONException error) {
            books = new JSONArray();
        }
        boolean removedSample = removeLegacySampleBook();
        try {
            unitFolders = new JSONObject(storage.getString("unitFolders", "{}"));
        } catch (JSONException invalid) {
            unitFolders = new JSONObject();
        }
        try {
            unitFlags = new JSONObject(storage.getString("unitFlags", "{}"));
        } catch (JSONException invalid) {
            unitFlags = new JSONObject();
        }
        if (state != null && !removedSample) {
            bookIndex = state.getInt("book", -1);
            if (bookIndex >= bookCount()) bookIndex = -1;
            homePage = state.getInt("homePage");
            unit = state.getInt("unit");
            updateBook = state.getInt("updateBook", -1);
            importName = state.getString("importName", "");
            activeFolder = state.getString("folder");
            activeGrammarFolder = state.getString("grammarFolder");
            grammarFavoritesOnly = state.getBoolean("grammarFavorites");
            favoritesOnly = state.getBoolean("favorites");
            bookScreen = state.getString("bookScreen", "quizSetup");
            if (state.getBoolean("importScreen")) {
                String file = state.getString("importUri");
                if (file == null) showImportScreen(updateBook);
                else readImport(Uri.parse(file), updateBook);
                return;
            }
            quiz = bookIndex < 0 ? null : state.getIntArray("quiz");
            if (quiz != null) {
                index = state.getInt("index");
                picked = state.getInt("picked", -1);
                correct = state.getInt("correct");
                secondsPerQuestion = state.getInt("secondsPerQuestion");
                deadline = state.getLong("deadline");
                answers = state.getIntArray("answers");
                reversedGrades = state.getBooleanArray("reversedGrades");
                if (reversedGrades == null) reversedGrades = new boolean[quiz.length];
                choiceOrder = state.getIntArray("choiceOrder");
                if (choiceOrder == null) choiceOrder = new int[] {0, 1, 2, 3};
                quizChoiceOrders = state.getIntArray("quizChoiceOrders");
                if (quizChoiceOrders == null) {
                    prepareQuizChoiceOrders();
                    if (index < quiz.length) System.arraycopy(choiceOrder, 0, quizChoiceOrders, index * 4, 4);
                }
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
                if ("editor".equals(bookScreen) || "history".equals(bookScreen) || "settings".equals(bookScreen)) {
                    showBookSettings(bookIndex);
                } else {
                    showQuizSetup(bookIndex);
                }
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
        state.putBoolean("importScreen", importScreen);
        state.putString("importName", importName);
        if (importUri != null) state.putString("importUri", importUri.toString());
        state.putString("folder", activeFolder);
        state.putString("grammarFolder", activeGrammarFolder);
        state.putBoolean("grammarFavorites", grammarFavoritesOnly);
        state.putBoolean("favorites", favoritesOnly);
        state.putString("bookScreen", bookScreen);
        state.putIntArray("quiz", quiz);
        state.putInt("index", index);
        state.putInt("picked", picked);
        state.putInt("correct", correct);
        state.putIntArray("answers", answers);
        state.putBooleanArray("reversedGrades", reversedGrades);
        state.putIntArray("choiceOrder", choiceOrder);
        state.putIntArray("quizChoiceOrders", quizChoiceOrders);
        state.putInt("secondsPerQuestion", secondsPerQuestion);
        state.putLong("deadline", quizSettingsOpenedAt == 0 ? deadline
                : SystemClock.elapsedRealtime() + Math.max(0, deadline - quizSettingsOpenedAt));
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
        closeDrawer(false);
        importScreen = false;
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
        int buttonColor = getResources().getColor(R.color.button_primary);
        HomeSlides slides = new HomeSlides(this, page -> {
            homePage = page;
            for (int i = 0; i < tabButtons.length; i++) {
                boolean active = i == page;
                tabButtons[i].setSelected(active);
                tabButtons[i].setTextColor(active ? TEXT : MUTED);
                tabButtons[i].setBackground(active ? shape(0xfff3e3ff, 18, buttonColor)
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
        iconButton(header, R.drawable.ic_menu_hamburger, getString(R.string.manage_folders), this::showGrammarFolders);
        TextView title = new TextView(this);
        title.setText(grammarFavoritesOnly ? getString(R.string.favorites)
                : activeGrammarFolder == null || isSummitFolder(activeGrammarFolder) ? getString(R.string.grammar_books)
                : activeGrammarFolder.isEmpty() ? getString(R.string.default_folder) : activeGrammarFolder);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(48), 1));
        grammarSelectionBar = new SelectionBar(panel, true);
        ScrollView grammarScroll = new ScrollView(this);
        panel.addView(grammarScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        grammarList = column();
        grammarScroll.addView(grammarList);
        renderGrammar();
    }

    private void renderGrammar() {
        List<Integer> visible = visibleUnits();
        grammarSelectionBar.update(visible);
        grammarList.removeAllViews();
        for (int number : visible) {
            String folder = unitFolders.optString(String.valueOf(number));
            try (BufferedReader reader = openUnit(number)) {
                String subtitle = reader.readLine();
                if (!folder.isEmpty() && !isSummitFolder(folder)) subtitle += " · " + folder;
                View entry = getLayoutInflater().inflate(R.layout.row_book, grammarList, false);
                ((TextView) entry.findViewById(R.id.bookName)).setText(unitTitle(number));
                ((TextView) entry.findViewById(R.id.bookStats)).setText(subtitle);
                entry.findViewById(R.id.bookDate).setVisibility(View.GONE);
                showSelectionFlags(entry, unitState(number), grammarSelection.contains(number));
                add(grammarList, entry, 10);
                entry.setFocusable(true);
                entry.setOnClickListener(view -> {
                    if (!grammarSelecting) showUnit(number);
                    else {
                        toggleUnitSelection(number);
                    }
                });
                entry.setOnLongClickListener(view -> {
                    if (!grammarSelecting) {
                        grammarSelecting = true;
                        grammarSelection.clear();
                    }
                    toggleUnitSelection(number);
                    return true;
                });
            } catch (IOException error) {
                label(grammarList, unitTitle(number) + " · " + getString(R.string.grammar_unavailable),
                        15, MUTED, false, 10);
            }
        }
        if (grammarList.getChildCount() == 0) {
            label(card(grammarList, 8), getString(R.string.no_units), 16, MUTED, false, 0);
        }
    }

    private boolean isSummitFolder(String folder) {
        return folder.trim().matches("(?i)summit(?:\\s*[12])?");
    }

    private void toggleUnitSelection(int number) {
        if (!grammarSelection.add(number)) grammarSelection.remove(number);
        renderGrammar();
    }

    private JSONObject unitState(int number) {
        JSONObject state = unitFlags.optJSONObject(String.valueOf(number));
        return state == null ? new JSONObject() : state;
    }

    private List<Integer> visibleUnits() {
        List<Integer> numbers = new ArrayList<>();
        for (int number = 1; number <= UNIT_COUNT; number++) {
            JSONObject state = unitState(number);
            if (state.optBoolean("deleted")) continue;
            if (grammarFavoritesOnly && !state.optBoolean("favorite")) continue;
            if (!grammarFavoritesOnly && activeGrammarFolder != null
                    && !activeGrammarFolder.equals(unitFolders.optString(String.valueOf(number)))) continue;
            numbers.add(number);
        }
        Collections.sort(numbers, (first, second) -> {
            long a = unitState(first).optLong("pin");
            long b = unitState(second).optLong("pin");
            int byPin = Long.compare(a == 0 ? Long.MAX_VALUE : a, b == 0 ? Long.MAX_VALUE : b);
            return byPin != 0 ? byPin : Integer.compare(unitVolume(first), unitVolume(second));
        });
        return numbers;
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
        if (!openDrawer()) return;
        drawerRow(getString(R.string.grammar_books), String.valueOf(countUnits(null, false)),
                activeGrammarFolder == null && !grammarFavoritesOnly, () -> openGrammarFolder(null, false));
        drawerRow(getString(R.string.default_folder), String.valueOf(countUnits("", false)),
                "".equals(activeGrammarFolder) && !grammarFavoritesOnly, () -> openGrammarFolder("", false));
        drawerRow(getString(R.string.favorites), String.valueOf(countUnits(null, true)),
                grammarFavoritesOnly, () -> openGrammarFolder(null, true));
        for (String folder : grammarFolders()) {
            drawerRow(folder, String.valueOf(countUnits(folder, false)), folder.equals(activeGrammarFolder),
                    () -> openGrammarFolder(folder, false));
        }
        drawerRow(getString(R.string.manage_folders), null, false, this::manageGrammarFolders);
        drawerDivider();
        drawerRow(getString(R.string.language), currentLanguageName(), false, this::chooseLanguage);
        drawerRow(getString(R.string.display_settings), null, false, () -> showDisplaySettings(this::showLibrary));
    }

    private int countUnits(String folder, boolean favorites) {
        int count = 0;
        for (int number = 1; number <= UNIT_COUNT; number++) {
            JSONObject state = unitState(number);
            if (state.optBoolean("deleted")) continue;
            if (favorites ? state.optBoolean("favorite")
                    : folder == null || folder.equals(unitFolders.optString(String.valueOf(number)))) count++;
        }
        return count;
    }

    private void openGrammarFolder(String folder, boolean favorites) {
        activeGrammarFolder = folder;
        grammarFavoritesOnly = favorites;
        showLibrary();
    }

    private void moveSelectedUnits() {
        List<String> folders = grammarFolders();
        List<String> choices = new ArrayList<>(folders);
        choices.add(0, getString(R.string.default_folder));
        new AlertDialog.Builder(this).setTitle(R.string.move_folder)
                .setItems(choices.toArray(new String[0]), (dialog, index) -> {
                    for (int number : grammarSelection) {
                        String key = String.valueOf(number);
                        if (index == 0) unitFolders.remove(key);
                        else put(unitFolders, key, folders.get(index - 1));
                    }
                    finishGrammarEdit();
                }).setNegativeButton(R.string.cancel_item, null).show();
    }

    private void deleteSelectedUnits() {
        new AlertDialog.Builder(this).setMessage(R.string.delete_units)
                .setNegativeButton(R.string.cancel_item, null)
                .setPositiveButton(R.string.delete_item, (dialog, button) -> {
                    for (int number : grammarSelection) {
                        String key = String.valueOf(number);
                        JSONObject deleted = new JSONObject();
                        put(deleted, "deleted", true);
                        put(unitFlags, key, deleted);
                        unitFolders.remove(key);
                    }
                    finishGrammarEdit();
                }).show();
    }

    private void favoriteSelectedUnits(boolean favorite) {
        for (int number : grammarSelection) {
            JSONObject state = unitState(number);
            put(state, "favorite", favorite);
            put(unitFlags, String.valueOf(number), state);
        }
        finishGrammarEdit();
    }

    private void pinSelectedUnits(boolean remove) {
        long sequence = storage.getLong("unitPinSequence", 0);
        for (int number : grammarSelection) {
            JSONObject state = unitState(number);
            if (remove) put(state, "pin", 0);
            else if (state.optLong("pin") == 0) put(state, "pin", ++sequence);
            put(unitFlags, String.valueOf(number), state);
        }
        storage.edit().putLong("unitPinSequence", sequence).apply();
        finishGrammarEdit();
    }

    private void finishGrammarEdit() {
        storage.edit().putString("unitFolders", unitFolders.toString())
                .putString("unitFlags", unitFlags.toString()).apply();
        grammarSelection.clear();
        grammarSelecting = false;
        showLibrary();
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
            for (int number = 1; number <= UNIT_COUNT; number++) {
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

    private void setupWorkbookSlide(FrameLayout workbookSlide) {
        LinearLayout shell = column();
        workbookSlide.addView(shell, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout header = new LinearLayout(this);
        add(shell, header, 4);
        iconButton(header, R.drawable.ic_menu_hamburger, getString(R.string.manage_folders), this::showLibraryMenu);
        String current = favoritesOnly ? getString(R.string.favorites)
                : activeFolder == null ? getString(R.string.all_books)
                : activeFolder.isEmpty() ? getString(R.string.default_folder) : activeFolder;
        TextView folder = new TextView(this);
        folder.setText(current);
        folder.setTextSize(18);
        folder.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        folder.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(folder, new LinearLayout.LayoutParams(0, dp(48), 1));
        EditText search = new EditText(this);
        search.setHint(R.string.search_books);
        search.setText(query);
        search.setSingleLine(true);
        search.setVisibility(searchOpen || !query.isEmpty() ? View.VISIBLE : View.GONE);
        ImageButton searchButton = iconButton(header, android.R.drawable.ic_menu_search,
                getString(R.string.search_books), () -> toggleBookSearch(search));
        searchButton.setImageTintList(ColorStateList.valueOf(TEXT));
        searchButton.setPadding(dp(12), dp(12), dp(12), dp(12));
        add(shell, search, 2);
        workbookSelectionBar = new SelectionBar(shell, false);
        ScrollView scrollList = new ScrollView(this);
        shell.addView(scrollList, new LinearLayout.LayoutParams(-1, 0, 1));
        workbookList = column();
        workbookList.setPadding(0, 0, 0, dp(80));
        scrollList.addView(workbookList);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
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
        importButton.setColorFilter(TEXT);
        importButton.setContentDescription(getString(R.string.add_workbook));
        importButton.setElevation(dp(6));
        importButton.setEnabled(!importing);
        importButton.setOnClickListener(view -> startImport(-1));
        FrameLayout.LayoutParams fab = new FrameLayout.LayoutParams(dp(62), dp(62), Gravity.BOTTOM | Gravity.END);
        fab.setMargins(dp(12), dp(12), dp(12), dp(12));
        workbookSlide.addView(importButton, fab);
    }

    private void toggleBookSearch(EditText search) {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        searchOpen = search.getVisibility() != View.VISIBLE;
        if (searchOpen) {
            search.setVisibility(View.VISIBLE);
            search.requestFocus();
            if (keyboard != null) search.post(() -> keyboard.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT));
        } else {
            search.setText("");
            search.clearFocus();
            if (keyboard != null) keyboard.hideSoftInputFromWindow(search.getWindowToken(), 0);
            search.setVisibility(View.GONE);
        }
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
        button.setTextColor(TEXT);
        button.setOnClickListener(view -> callback.run());
        row.addView(button, new LinearLayout.LayoutParams(-2, dp(48)));
        return button;
    }

    private ImageButton iconButton(LinearLayout row, int graphic, String title, Runnable callback) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(graphic);
        button.setBackgroundResource(R.drawable.bg_icon_button);
        button.setContentDescription(title);
        button.setPadding(dp(13), dp(13), dp(13), dp(13));
        button.setOnClickListener(view -> callback.run());
        row.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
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
            if (sort < 2) {
                int order = NaturalNameOrder.compare(a.optString("name"), b.optString("name"));
                return sort == 0 ? order : -order;
            }
            int dateOrder = Long.compare(modifiedAt(a), modifiedAt(b));
            if (dateOrder == 0) dateOrder = Integer.compare(left, right);
            return sort == 2 ? -dateOrder : dateOrder;
        });
        return result;
    }

    private void renderWorkbooks() {
        workbookList.removeAllViews();
        List<Integer> visible = visibleBooks();
        workbookSelectionBar.update(visible);
        if (visible.isEmpty() || importing) {
            label(card(workbookList, 8), getString(importing ? R.string.loading_books : R.string.no_results),
                    16, MUTED, false, 0);
        }
        for (int position : visible) {
            JSONObject book = bookAt(position);
            String stats = bookSummary(book.optJSONArray("questions"));
            String folder = book.optString("folder");
            if (!folder.isEmpty() && !isSummitFolder(folder)) stats += " · " + folder;
            boolean editable = !importing;
            View entry = getLayoutInflater().inflate(R.layout.row_book, workbookList, false);
            TextView title = entry.findViewById(R.id.bookName);
            title.setText(book.optString("name"));
            ((TextView) entry.findViewById(R.id.bookStats)).setText(stats);
            showSelectionFlags(entry, book, selection.contains(position));
            TextView date = entry.findViewById(R.id.bookDate);
            long modified = modifiedAt(book);
            String dateText = modified == 0 ? "—" : java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT,
                    new Locale(storage.getString("uiLanguage", "ko"))).format(new java.util.Date(modified));
            date.setText(getString(R.string.modified_date, dateText));
            add(workbookList, entry, 10);
            entry.setFocusable(true);
            entry.setOnClickListener(view -> {
                if (selecting && editable) toggleSelection(position);
                else if (!selecting && !importing) showQuizSetup(position);
            });
            if (editable) entry.setOnLongClickListener(view -> {
                if (!selecting) {
                    selecting = true;
                    selection.clear();
                }
                toggleSelection(position);
                return true;
            });
        }
    }

    private void showSelectionFlags(View entry, JSONObject values, boolean selected) {
        entry.findViewById(R.id.bookFavorite).setVisibility(values.optBoolean("favorite") ? View.VISIBLE : View.GONE);
        entry.findViewById(R.id.bookPin).setVisibility(values.optLong("pin") > 0 ? View.VISIBLE : View.GONE);
        entry.setSelected(selected);
        if (selected) {
            entry.setBackgroundResource(R.drawable.bg_book_selected_glow);
            entry.setPadding(dp(20), dp(20), dp(20), dp(20));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                entry.setOutlineAmbientShadowColor(PURPLE);
                entry.setOutlineSpotShadowColor(PURPLE);
            }
            entry.setElevation(dp(3));
        }
    }

    private final class SelectionBar {
        private final boolean grammar;
        private final CheckBox selectAll;
        private final TextView count;
        private final LinearLayout actions;
        private final LinearLayout panel;

        SelectionBar(LinearLayout parent, boolean grammar) {
            this.grammar = grammar;
            panel = column();
            add(parent, panel, 0);
            LinearLayout summary = new LinearLayout(MainActivity.this);
            summary.setGravity(Gravity.CENTER_VERTICAL);
            selectAll = new CheckBox(MainActivity.this);
            selectAll.setText(R.string.select_all);
            selectAll.setMinHeight(dp(48));
            summary.addView(selectAll);
            count = new TextView(MainActivity.this);
            count.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            count.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            summary.addView(count, new LinearLayout.LayoutParams(0, dp(48), 1));
            add(panel, summary, 0);
            actions = new LinearLayout(MainActivity.this);
            actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            HorizontalScrollView tools = new HorizontalScrollView(MainActivity.this);
            tools.setFillViewport(true);
            tools.setHorizontalScrollBarEnabled(false);
            tools.addView(actions);
            add(panel, tools, 0);
        }

        void update(List<Integer> visible) {
            boolean active = grammar ? grammarSelecting : selecting;
            panel.setVisibility(active ? View.VISIBLE : View.GONE);
            if (!active) return;
            Set<Integer> selected = grammar ? grammarSelection : selection;
            selectAll.setOnCheckedChangeListener(null);
            selectAll.setChecked(!visible.isEmpty() && selected.containsAll(visible));
            selectAll.setEnabled(!visible.isEmpty());
            selectAll.setOnCheckedChangeListener((view, checked) -> {
                if (checked) selected.addAll(visible);
                else selected.removeAll(visible);
                if (grammar) renderGrammar();
                else renderWorkbooks();
            });
            count.setText(getString(R.string.select_items) + " (" + selected.size() + ")");

            boolean enabled = !selected.isEmpty();
            boolean allFavorites = enabled;
            boolean allPinned = enabled;
            for (int position : selected) {
                JSONObject state = grammar ? unitState(position) : bookAt(position);
                allFavorites &= state.optBoolean("favorite");
                allPinned &= state.optLong("pin") > 0;
            }
            boolean favorite = !allFavorites;
            boolean unpin = allPinned;
            actions.removeAllViews();
            selectionIcon(R.drawable.ic_action_move, getString(R.string.move_folder), true,
                    grammar ? MainActivity.this::moveSelectedUnits : MainActivity.this::chooseMoveFolder).setEnabled(enabled);
            selectionIcon(R.drawable.ic_action_delete, getString(R.string.delete_item), true,
                    grammar ? MainActivity.this::deleteSelectedUnits : MainActivity.this::confirmDeleteBooks).setEnabled(enabled);
            selectionIcon(R.drawable.ic_favorite_toggle, getString(favorite ? R.string.favorites : R.string.remove_favorites), false,
                    () -> {
                        if (grammar) favoriteSelectedUnits(favorite);
                        else setSelectedProperty("favorite", favorite);
                    }).setEnabled(enabled);
            selectionIcon(R.drawable.ic_pin_toggle, getString(unpin ? R.string.unpin_items : R.string.pin_items), false,
                    () -> {
                        if (grammar) pinSelectedUnits(unpin);
                        else setSelectedPins(unpin);
                    }).setEnabled(enabled);
            selectionIcon(R.drawable.ic_action_close, getString(R.string.cancel_selection), true,
                    () -> cancelSelection(grammar));
        }

        private ImageButton selectionIcon(int drawable, String name, boolean tint, Runnable click) {
            ImageButton button = iconButton(actions, drawable, name, click);
            if (tint) button.setImageTintList(ColorStateList.valueOf(TEXT));
            int padding = dp(12);
            button.setPadding(padding, padding, padding, padding);
            return button;
        }
    }

    private void cancelSelection(boolean grammar) {
        if (grammar) {
            grammarSelection.clear();
            grammarSelecting = false;
            renderGrammar();
        } else {
            selection.clear();
            selecting = false;
            renderWorkbooks();
        }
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
        if (openDrawer()) populateWorkbookDrawer();
    }

    private void populateWorkbookDrawer() {
        while (drawerMenu.getChildCount() > 1) drawerMenu.removeViewAt(1);
        drawerRow(getString(R.string.all_books), String.valueOf(bookCount()), activeFolder == null && !favoritesOnly,
                () -> selectFolder(null, false));
        drawerRow(getString(R.string.default_folder), String.valueOf(folderCount("", false)),
                "".equals(activeFolder) && !favoritesOnly, () -> selectFolder("", false));
        drawerRow(getString(R.string.favorites), String.valueOf(folderCount(null, true)),
                favoritesOnly, () -> selectFolder(null, true));
        for (String folder : sortedFolders()) {
            drawerRow(folder, String.valueOf(folderCount(folder, false)), folder.equals(activeFolder),
                    () -> selectFolder(folder, false)).setOnLongClickListener(view -> {
                        if (!importing) editFolder(folder);
                        return true;
                    });
        }
        drawerRow(getString(R.string.manage_folders), null, false, () -> {
            if (!importing) manageFolders();
        });
        drawerDivider();
        drawerRow(getString(R.string.book_sort), sortLabels(false)[storage.getInt("bookSort", 2)],
                false, () -> chooseSort(false));
        drawerRow(getString(R.string.folder_sort), sortLabels(true)[storage.getInt("folderSort", 0)],
                false, () -> chooseSort(true));
        drawerRow(getString(R.string.language), currentLanguageName(), false, () -> {
            if (!importing) chooseLanguage();
        });
        drawerRow(getString(R.string.display_settings), null, false, () -> showDisplaySettings(this::showLibrary));
    }

    private void selectFolder(String folder, boolean favorites) {
        activeFolder = folder;
        favoritesOnly = favorites;
        showLibrary();
    }

    private int folderCount(String folder, boolean favorites) {
        int count = 0;
        for (int i = 0; i < bookCount(); i++) {
            JSONObject book = bookAt(i);
            if (favorites ? book.optBoolean("favorite") : folder.equals(book.optString("folder"))) count++;
        }
        return count;
    }

    private boolean openDrawer() {
        if (drawerLayer != null) return false;
        FrameLayout root = findViewById(android.R.id.content);
        drawerLayer = new FrameLayout(this);
        drawerLayer.setBackgroundColor(0x66000000);
        drawerLayer.setOnClickListener(view -> closeDrawer(true));
        if (root.getChildCount() > 0) {
            root.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        root.addView(drawerLayer, new FrameLayout.LayoutParams(-1, -1));
        ScrollView list = new ScrollView(this);
        list.setFillViewport(true);
        list.setBackgroundColor(WHITE);
        list.setOnClickListener(view -> {});
        int width = Math.min(dp(320), (int) (getResources().getDisplayMetrics().widthPixels * .84f));
        drawerLayer.addView(list, new FrameLayout.LayoutParams(width, -1, Gravity.START));
        drawerMenu = column();
        drawerMenu.setPadding(dp(18), dp(32), dp(18), dp(20));
        list.addView(drawerMenu);
        TextView header = label(drawerMenu, getString(R.string.in_app_name), 22, TEXT, true, 0);
        header.setPadding(dp(10), 0, 0, dp(24));
        list.setTranslationX(-width);
        list.animate().translationX(0).setDuration(220).start();
        return true;
    }

    private void closeDrawer(boolean animate) {
        if (drawerLayer == null) return;
        FrameLayout root = (FrameLayout) drawerLayer.getParent();
        FrameLayout layer = drawerLayer;
        drawerLayer = null;
        drawerMenu = null;
        if (root == null) return;
        if (root.getChildCount() > 0) root.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (animate) {
            layer.setClickable(false);
            layer.animate().alpha(0).setDuration(150).withEndAction(() -> root.removeView(layer)).start();
        } else root.removeView(layer);
    }

    private LinearLayout drawerRow(String name, String value, boolean active, Runnable callback) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(14), dp(12), dp(14));
        if (active) row.setBackground(shape(BORDER, 14, BORDER));
        TextView title = new TextView(this);
        title.setText(name);
        title.setTextSize(16);
        title.setTextColor(TEXT);
        row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        if (value != null) {
            TextView detail = new TextView(this);
            detail.setText(value);
            detail.setTextSize(13);
            detail.setTextColor(MUTED);
            detail.setGravity(Gravity.END);
            row.addView(detail);
        }
        drawerMenu.addView(row, new LinearLayout.LayoutParams(-1, -2));
        row.setFocusable(true);
        row.setOnClickListener(view -> callback.run());
        return row;
    }

    private void drawerDivider() {
        View line = new View(this);
        line.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, dp(1));
        layout.setMargins(0, dp(10), 0, dp(10));
        drawerMenu.addView(line, layout);
    }

    private String currentLanguageName() {
        String language = storage.getString("uiLanguage", "ko");
        return LANGUAGE_NAMES[Math.max(0, java.util.Arrays.asList(LANGUAGE_CODES).indexOf(language))];
    }

    private String[] sortLabels(boolean folder) {
        return new String[]{getString(R.string.sort_az), getString(R.string.sort_za),
                getString(folder ? R.string.sort_created_new : R.string.sort_modified_new),
                getString(folder ? R.string.sort_created_old : R.string.sort_modified_old)};
    }

    private void chooseSort(boolean folder) {
        String key = folder ? "folderSort" : "bookSort";
        int current = storage.getInt(key, folder ? 0 : 2);
        String[] labels = sortLabels(folder);
        new AlertDialog.Builder(this).setTitle(folder ? R.string.folder_sort : R.string.book_sort)
                .setSingleChoiceItems(labels, current, (dialog, which) -> {
                    storage.edit().putInt(key, which).apply();
                    dialog.dismiss();
                    renderWorkbooks();
                    if (drawerMenu != null) populateWorkbookDrawer();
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

    private long modifiedAt(JSONObject book) {
        return book.optLong("updatedAt", book.optLong("createdAt"));
    }

    private void touchBook(JSONObject book) {
        put(book, "updatedAt", System.currentTimeMillis());
    }

    private void saveBookChanges(JSONObject book) {
        touchBook(book);
        saveLibrary();
    }

    private int mainFontSize(int fallback) {
        return storage.getInt("workbookMainFont", fallback);
    }

    private int explanationFontSize(int fallback) {
        return storage.getInt("workbookExplanationFont", fallback);
    }

    private int quizChoiceFontSize() {
        return storage.getInt("quizChoiceFont", mainFontSize(16));
    }

    private AlertDialog showDisplaySettings(Runnable refresh) {
        return showDisplaySettings(false, refresh);
    }

    private AlertDialog showDisplaySettings(boolean grammar, Runnable refresh) {
        String titleKey = grammar ? "grammarTitleFont" : "workbookMainFont";
        String bodyKey = grammar ? "grammarBodyFont" : "workbookExplanationFont";
        LinearLayout fields = column();
        fields.setPadding(dp(20), 0, dp(20), 0);
        EditText mainSize = fontInput(fields, grammar ? R.string.grammar_title_font : R.string.main_font_size,
                storage.getInt(titleKey, grammar ? 17 : 20));
        EditText choiceSize = grammar ? null
                : fontInput(fields, R.string.quiz_choice_font_size, quizChoiceFontSize());
        EditText explanationSize = fontInput(fields, grammar ? R.string.grammar_body_font : R.string.explanation_font_size,
                storage.getInt(bodyKey, 15));
        ScrollView form = new ScrollView(this);
        form.addView(fields);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(grammar ? R.string.grammar_font_settings : R.string.workbook_font_settings)
                .setView(form).setNegativeButton(R.string.cancel_item, null)
                .setNeutralButton(R.string.default_folder, (view, button) -> {
                    SharedPreferences.Editor reset = storage.edit().remove(titleKey).remove(bodyKey);
                    if (choiceSize != null) reset.remove("quizChoiceFont");
                    reset.apply();
                    refresh.run();
                }).setPositiveButton(R.string.save_item, null).create();
        dialog.setOnShowListener(view -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            int main = validateFontSize(mainSize, 12, 60);
            int explanation = validateFontSize(explanationSize, 10, 36);
            if (main == 0 || explanation == 0) return;
            SharedPreferences.Editor settings = storage.edit().putInt(titleKey, main).putInt(bodyKey, explanation);
            if (choiceSize != null) {
                int choice = validateFontSize(choiceSize, 12, 60);
                if (choice == 0) return;
                settings.putInt("quizChoiceFont", choice);
            }
            settings.apply();
            dialog.dismiss();
            refresh.run();
        }));
        dialog.show();
        return dialog;
    }

    private EditText fontInput(LinearLayout fields, int title, int value) {
        label(fields, getString(title), 15, TEXT, true, 10);
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine(true);
        input.setText(String.valueOf(value));
        add(fields, input, 0);
        return input;
    }

    private int validateFontSize(EditText input, int minimum, int maximum) {
        try {
            int size = Integer.parseInt(input.getText().toString().trim());
            if (size >= minimum && size <= maximum) return size;
        } catch (NumberFormatException ignored) {
        }
        input.setError(getString(R.string.font_size_range, minimum, maximum));
        return 0;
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
        int chapter = unitChapter(number);
        String name = (chapter < 10 ? "0" : "") + chapter + ".txt";
        String folder = unitVolume(number) == 1 ? "grammar/summit1/" : "grammar/";
        return new BufferedReader(new InputStreamReader(getAssets().open(folder + name), StandardCharsets.UTF_8));
    }

    private int unitVolume(int number) {
        return number <= UNITS_PER_VOLUME ? 2 : 1;
    }

    private int unitChapter(int number) {
        return (number - 1) % UNITS_PER_VOLUME + 1;
    }

    private String unitTitle(int number) {
        return "Unit " + unitChapter(number);
    }

    private void showUnit(int number) {
        unit = number;
        screen();
        LinearLayout header = topBar(unitTitle(number), this::showLibrary);
        try (BufferedReader reader = openUnit(number)) {
            TextView topic = label(body, reader.readLine(), 24, TEXT, true, 14);
            List<TextView> titles = new ArrayList<>();
            List<TextView> paragraphs = new ArrayList<>();
            StringBuilder section = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) addGrammarSection(section, titles, paragraphs);
                else section.append(line).append('\n');
            }
            addGrammarSection(section, titles, paragraphs);
            Runnable updateFonts = () -> {
                topic.setTextSize(storage.getInt("grammarTitleFont", 24));
                int titleSize = storage.getInt("grammarTitleFont", 17);
                int bodySize = storage.getInt("grammarBodyFont", 15);
                for (TextView title : titles) title.setTextSize(titleSize);
                for (TextView paragraph : paragraphs) paragraph.setTextSize(bodySize);
            };
            updateFonts.run();
            iconButton(header, R.drawable.ic_settings, getString(R.string.grammar_font_settings),
                    () -> showDisplaySettings(true, updateFonts));
        } catch (IOException error) {
            label(body, getString(R.string.grammar_unavailable), 15, MUTED, false, 12);
        }
    }

    private void addGrammarSection(StringBuilder section, List<TextView> titles, List<TextView> paragraphs) {
        if (section.length() == 0) return;
        String[] parts = section.toString().trim().split("\\n", 2);
        LinearLayout block = card(10);
        if (parts.length == 2) {
            block.setPadding(dp(18), dp(8), dp(18), dp(8));
            TextView heading = label(block, parts[0], 17, TEXT, true, 0);
            heading.setPadding(0, dp(5), 0, dp(5));
            heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.setFocusable(true);
            titles.add(heading);
            TextView copy = label(block, parts[1], 15, TEXT, false, 8);
            paragraphs.add(copy);
            copy.setLineSpacing(dp(4), 1f);
            copy.setTextIsSelectable(true);
            copy.setVisibility(View.GONE);
            heading.setOnClickListener(view -> {
                boolean expand = copy.getVisibility() != View.VISIBLE;
                copy.setVisibility(expand ? View.VISIBLE : View.GONE);
            });
        } else {
            TextView copy = label(block, section.toString().trim(), 15, TEXT, false, 0);
            paragraphs.add(copy);
            copy.setLineSpacing(dp(4), 1f);
            copy.setTextIsSelectable(true);
        }
        section.setLength(0);
    }

    private void startImport(int target) {
        importName = target < 0 ? "" : bookAt(target).optString("name");
        importFileName = "";
        importPreview = null;
        importArchive = null;
        importUri = null;
        showImportScreen(target);
    }

    private void showImportScreen(int target) {
        importScreen = true;
        updateBook = target;
        setContentView(R.layout.activity_import);
        EditText name = findViewById(R.id.bookNameInput);
        name.setVisibility(importArchive == null ? View.VISIBLE : View.GONE);
        name.setEnabled(target < 0);
        name.setText(importName);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                importName = s.toString();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        ((TextView) findViewById(R.id.importTitle)).setText(target < 0 ? R.string.excel_import : R.string.update_book);
        View choose = findViewById(R.id.chooseFileButton);
        choose.setEnabled(!importing);
        choose.setOnClickListener(view -> pickFile(target < 0 ? PICK_FILE : UPDATE_FILE));
        TextView file = findViewById(R.id.selectedFileText);
        file.setText(importing ? getString(R.string.loading_books)
                : importFileName.isEmpty() ? getString(R.string.no_file) : importFileName);
        findViewById(R.id.saveImportButton).setOnClickListener(view -> {
            if (importArchive != null) {
                completeImport("", null, -1);
                return;
            }
            String title = importName.trim();
            if (title.isEmpty()) {
                name.setError(getString(R.string.workbook_name));
                name.requestFocus();
                return;
            }
            completeImport(title, importPreview, target);
        });
        updateImportPreview();
    }

    private void updateImportPreview() {
        boolean ready = importPreview != null && !importing;
        LinearLayout preview = findViewById(R.id.previewContainer);
        preview.removeAllViews();
        if (importArchive != null && !importing) {
            int count = 0;
            for (int i = 0; i < importArchive.length(); i++) {
                JSONObject book = importArchive.optJSONObject(i);
                int questions = book.optJSONArray("questions").length();
                count += questions;
                LinearLayout row = card(preview, 8);
                label(row, book.optString("name"), 17, TEXT, true, 0);
                label(row, getString(R.string.book_count, questions), 14, MUTED, false, 4);
            }
            ((TextView) findViewById(R.id.importSummary)).setText(
                    getString(R.string.archive_import_summary, importArchive.length(), count));
            findViewById(R.id.saveImportButton).setEnabled(true);
            return;
        }
        if (ready) {
            for (int i = 0; i < importPreview.length(); i++) {
                JSONObject item = importPreview.optJSONObject(i);
                View entry = getLayoutInflater().inflate(R.layout.row_preview, preview, false);
                ((TextView) entry.findViewById(R.id.previewRowNumber)).setText(String.valueOf(i + 1));
                TextView prompt = entry.findViewById(R.id.previewTerm);
                prompt.setText(item.optString("prompt"));
                int answer = item.optInt("answer");
                TextView option = entry.findViewById(R.id.previewMeaning);
                option.setText(item.optJSONArray("choices").optString(answer));
                TextView explanation = entry.findViewById(R.id.previewExample);
                String answerExplanation = item.optJSONArray("explanations").optString(answer);
                explanation.setText(answerExplanation);
                explanation.setVisibility(answerExplanation.isEmpty() ? View.GONE : View.VISIBLE);
                add(preview, entry, 8);
            }
        }
        ((TextView) findViewById(R.id.importSummary)).setText(ready
                ? getString(R.string.book_count, importPreview.length()) : getString(R.string.no_file));
        findViewById(R.id.saveImportButton).setEnabled(ready && importPreview.length() > 0);
    }

    private void pickFile(int request) {
        if (importing) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        String excel = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        if (request == PICK_FILE) {
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {excel, "application/zip", "application/x-zip-compressed"});
        } else {
            intent.setType(excel);
        }
        startActivityForResult(intent, request);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request != PICK_FILE && request != UPDATE_FILE)
                || result != RESULT_OK || data == null || data.getData() == null) return;
        int target = request == UPDATE_FILE ? updateBook : -1;
        readImport(data.getData(), target);
    }

    private void readImport(Uri uri, int target) {
        importPreview = null;
        importArchive = null;
        importUri = uri;
        importing = true;
        showImportScreen(target);
        new Thread(() -> importFile(uri, target), "workbook-import").start();
    }

    private void importFile(Uri uri, int target) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalArgumentException(getString(R.string.excel_open_failed));
            String name = fileName(uri);
            String lower = name.toLowerCase(Locale.ROOT);
            String type = getContentResolver().getType(uri);
            boolean archive = target < 0 && (lower.endsWith(".zip") || (!lower.endsWith(".xlsx")
                    && ("application/zip".equals(type) || "application/x-zip-compressed".equals(type))));
            JSONArray parsed = archive ? WorkbookImport.readArchive(this, input) : XlsxQuestions.read(input);
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                importing = false;
                importFileName = name;
                if (archive) {
                    importArchive = parsed;
                } else {
                    if (importName.trim().isEmpty()) importName = name.replaceFirst("(?i)\\.xlsx$", "");
                    importPreview = parsed;
                }
                showImportScreen(target);
            });
        } catch (Exception error) {
            runOnUiThread(() -> importError(error));
        }
    }

    private void completeImport(String name, JSONArray questions, int target) {
        if (isDestroyed() || isFinishing()) return;
        importing = false;
        try {
            if (target >= 0) {
                JSONObject book = books.getJSONObject(target);
                WorkbookImport.replace(book, questions);
                touchBook(book);
            } else if (importArchive != null) {
                for (int i = 0; i < importArchive.length(); i++) books.put(importArchive.optJSONObject(i));
            } else WorkbookImport.append(books, name, questions);
            saveLibrary();
        } catch (Exception error) {
            importError(error);
            return;
        }
        homePage = 0;
        importScreen = false;
        importPreview = null;
        importArchive = null;
        importUri = null;
        if (target >= 0) showBookSettings(target);
        else showLibrary();
    }

    private void importError(Exception error) {
        if (isDestroyed() || isFinishing()) return;
        importing = false;
        importUri = null;
        showImportScreen(updateBook);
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
                if (name != null && !name.trim().isEmpty()) return name;
            }
        }
        return getString(R.string.excel_book);
    }

    private JSONArray bookQuestions() {
        return bookAt(bookIndex).optJSONArray("questions");
    }

    private int bookCount() {
        return books.length();
    }

    private JSONObject bookAt(int position) {
        return books.optJSONObject(position);
    }

    private boolean removeLegacySampleBook() {
        if (storage.getBoolean("sampleBookRemoved", false)) return false;
        boolean removed = false;
        if (storage.getBoolean("sampleBookAdded", false)) {
            for (int i = books.length() - 1; i >= 0; i--) {
                JSONObject book = books.optJSONObject(i);
                if (book == null || book.has("createdAt")) continue;
                boolean isSample = book.optString("name").equals("임시 문제집 · 영문법 맛보기");
                JSONArray questions = book.optJSONArray("questions");
                JSONObject first = questions == null ? null : questions.optJSONObject(0);
                if (isSample || (first != null && first.optString("prompt").endsWith("We ___ that movie last Friday."))) {
                    books.remove(i);
                    removed = true;
                }
            }
        }
        android.content.SharedPreferences.Editor edit = storage.edit()
                .putBoolean("sampleBookRemoved", true).remove("sampleRecent");
        if (removed) edit.putString("books", books.toString());
        edit.apply();
        return removed;
    }

    private String bookSummary(JSONArray questions) {
        int learned = 0;
        for (int i = 0; i < questions.length(); i++) if (questions.optJSONObject(i).optBoolean("learned")) learned++;
        return getString(R.string.book_summary, questions.length(), learned, questions.length() - learned);
    }

    private void confirmDeleteQuestion(JSONArray questions, int position, Runnable refresh) {
        new AlertDialog.Builder(this).setMessage(R.string.delete_question)
                .setNegativeButton(R.string.cancel_item, null)
                .setPositiveButton(R.string.delete_item, (dialog, button) -> {
                    questions.remove(position);
                    saveBookChanges(bookAt(bookIndex));
                    refresh.run();
                }).show();
    }

    private void showQuizSetup(int selected) {
        closeDrawer(false);
        bookIndex = selected;
        bookScreen = "quizSetup";
        quiz = null;
        stopTimer();
        setContentView(R.layout.activity_quiz_setup);
        findViewById(R.id.quizSetupBackButton).setOnClickListener(view -> showLibrary());
        findViewById(R.id.bookSettingsButton).setOnClickListener(view -> showBookSettings(selected));
        ((TextView) findViewById(R.id.quizBookTitle)).setText(bookAt(selected).optString("name"));
        RadioGroup order = findViewById(R.id.quizModeGroup);
        order.check(storage.getBoolean("quizShuffle", storage.getInt("quizQuestionOrder", 0) == 2)
                ? R.id.modeMeaningToTerm : R.id.modeTermToMeaning);
        SeekBar time = findViewById(R.id.quizTimeSeekBar);
        TextView timeValue = findViewById(R.id.quizTimeValue);
        time.setMax(QUIZ_MAX_TIME_SECONDS / QUIZ_TIME_STEP_SECONDS);
        ((TextView) findViewById(R.id.quizMaxTime)).setText(getString(R.string.time_seconds, QUIZ_MAX_TIME_SECONDS));
        timeValue.setText(R.string.no_time_limit);
        time.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int value, boolean fromUser) {
                timeValue.setText(value == 0 ? getString(R.string.no_time_limit)
                        : getString(R.string.time_seconds, value * QUIZ_TIME_STEP_SECONDS));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        EditText minimumInput = findViewById(R.id.quizMinIncorrectInput);
        EditText maximumInput = findViewById(R.id.quizMaxQuestionsInput);
        minimumInput.setText("0");
        TextView available = findViewById(R.id.quizAvailableCount);
        JSONArray questions = bookQuestions();
        CheckBox excludeCorrect = findViewById(R.id.quizExcludeCorrect);
        Runnable updateAvailable = () -> {
            int minimum = minimumIncorrect(minimumInput);
            available.setText(minimum < 0 ? getString(R.string.nonnegative_required)
                    : getString(R.string.available_questions, eligibleQuestions(questions, minimum, excludeCorrect.isChecked()).size()));
        };
        excludeCorrect.setOnCheckedChangeListener((button, checked) -> updateAvailable.run());
        minimumInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateAvailable.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        updateAvailable.run();

        View start = findViewById(R.id.startQuizButton);
        start.setOnClickListener(view -> {
            int minimum = minimumIncorrect(minimumInput);
            if (minimum < 0) {
                minimumInput.setError(getString(R.string.nonnegative_required));
                return;
            }
            List<Integer> eligible = eligibleQuestions(questions, minimum, excludeCorrect.isChecked());
            if (eligible.isEmpty()) {
                new AlertDialog.Builder(this).setMessage(R.string.no_eligible)
                        .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            int count = eligible.size();
            if (maximumInput.length() != 0) {
                count = minimumIncorrect(maximumInput);
                if (count < 1) {
                    maximumInput.setError(getString(R.string.positive_required));
                    return;
                }
                if (count > eligible.size()) {
                    maximumInput.setError(getString(R.string.quiz_limit_available, eligible.size()));
                    return;
                }
            }
            boolean shuffle = order.getCheckedRadioButtonId() == R.id.modeMeaningToTerm;
            if (shuffle) Collections.shuffle(eligible);
            storage.edit().putBoolean("quizShuffle", shuffle).apply();
            quiz = new int[count];
            for (int i = 0; i < count; i++) quiz[i] = eligible.get(i);
            secondsPerQuestion = time.getProgress() * QUIZ_TIME_STEP_SECONDS;
            InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.hideSoftInputFromWindow(view.getWindowToken(), 0);
            startQuiz();
        });
    }

    private List<Integer> eligibleQuestions(JSONArray questions, int minimum, boolean excludeCorrect) {
        List<Integer> eligible = new ArrayList<>();
        for (int i = 0; i < questions.length(); i++) {
            JSONObject question = questions.optJSONObject(i);
            if (question.optInt("incorrect") >= minimum && (!excludeCorrect || question.optInt("correct") == 0)) {
                eligible.add(i);
            }
        }
        return eligible;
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
        stopTimer();
        bookIndex = position;
        bookScreen = "settings";
        quiz = null;
        setContentView(R.layout.activity_book_settings);
        JSONObject book = bookAt(position);
        JSONArray questions = bookQuestions();
        TextView title = findViewById(R.id.settingsBookTitle);
        title.setText(book.optString("name"));
        ((TextView) findViewById(R.id.settingsBookStats)).setText(bookSummary(questions));
        findViewById(R.id.bookSettingsBackButton).setOnClickListener(view -> showQuizSetup(position));
        findViewById(R.id.bookFontSettingsButton).setOnClickListener(view ->
                showDisplaySettings(() -> showBookSettings(position)));
        bindSettingsAction(R.id.renameBookButton, true, () ->
                nameDialog(R.string.rename_item, book.optString("name"), name -> {
                    put(book, "name", name);
                    saveBookChanges(book);
                    showBookSettings(position);
                }));
        bindSettingsAction(R.id.updateBookButton, true, () -> {
            startImport(position);
        });
        bindSettingsAction(R.id.addWordButton, true,
                () -> editQuestion(position, -1, () -> showBookSettings(position)));
        bindSettingsAction(R.id.editQuestionButton, questions.length() > 0, () -> {
            String[] prompts = new String[questions.length()];
            for (int i = 0; i < prompts.length; i++) {
                prompts[i] = (i + 1) + ". " + questions.optJSONObject(i).optString("prompt");
            }
            new AlertDialog.Builder(this).setTitle(R.string.edit_question)
                    .setItems(prompts, (dialog, entry) -> editQuestion(position, entry, () -> showBookSettings(position)))
                    .setNegativeButton(R.string.cancel_item, null).show();
        });
        bindSettingsAction(R.id.resetMemorizedButton, true, () ->
                new AlertDialog.Builder(this).setMessage(R.string.reset_learned_confirm)
                        .setNegativeButton(R.string.cancel_item, null)
                        .setPositiveButton(R.string.reset_learned, (dialog, button) -> {
                            for (int i = 0; i < questions.length(); i++) put(questions.optJSONObject(i), "learned", false);
                            saveBookChanges(book);
                            showBookSettings(position);
                        }).show());
        bindSettingsAction(R.id.deleteBookButton, true, () ->
                new AlertDialog.Builder(this).setMessage(R.string.delete_books)
                        .setNegativeButton(R.string.cancel_item, null)
                        .setPositiveButton(R.string.delete_item, (dialog, button) -> {
                            books.remove(position);
                            saveLibrary();
                            showLibrary();
                        }).show());
        JSONArray recent = quizHistory(position);
        findViewById(R.id.recentQuizEmptyText).setVisibility(recent.length() == 0 ? View.VISIBLE : View.GONE);
        LinearLayout records = findViewById(R.id.recentQuizContainer);
        for (int i = 0; i < recent.length(); i++) {
            JSONObject attempt = recent.optJSONObject(i);
            String date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,
                    java.text.DateFormat.SHORT, new Locale(storage.getString("uiLanguage", "ko")))
                    .format(new java.util.Date(attempt.optLong("date")));
            String score = getString(R.string.quiz_score, attempt.optInt("correct"), attempt.optInt("total"));
            String time = attempt.optInt("seconds") == 0 ? getString(R.string.no_time_limit)
                    : getString(R.string.time_seconds, attempt.optInt("seconds"));
            libraryCard(records, date, score + " · " + time, () -> showPastQuiz(position, attempt));
        }
    }

    private void bindSettingsAction(int id, boolean enabled, Runnable action) {
        View view = findViewById(id);
        view.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (enabled) view.setOnClickListener(button -> action.run());
    }

    private JSONArray quizHistory(int position) {
        JSONArray recent = bookAt(position).optJSONArray("recent");
        return recent == null ? new JSONArray() : recent;
    }

    private void saveQuizHistory() {
        JSONObject attempt = new JSONObject();
        put(attempt, "date", System.currentTimeMillis());
        put(attempt, "correct", correct);
        put(attempt, "total", quiz.length);
        put(attempt, "seconds", secondsPerQuestion);
        put(attempt, "mistakes", quizMistakes());
        JSONArray previous = quizHistory(bookIndex);
        JSONArray recent = new JSONArray().put(attempt);
        for (int i = 0; i < Math.min(previous.length(), 4); i++) recent.put(previous.optJSONObject(i));
        put(bookAt(bookIndex), "recent", recent);
        saveLibrary();
    }

    private JSONArray quizMistakes() {
        JSONArray mistakes = new JSONArray();
        for (int i = 0; i < quiz.length; i++) {
            JSONObject question = bookQuestions().optJSONObject(quiz[i]);
            int answer = question.optInt("answer");
            if (isGradedCorrect(i, answer)) continue;
            JSONObject mistake = new JSONObject();
            JSONArray choices = question.optJSONArray("choices");
            JSONArray explanations = question.optJSONArray("explanations");
            put(mistake, "prompt", question.optString("prompt"));
            put(mistake, "answer", choices.optString(answer));
            put(mistake, "explanation", explanations.optString(answer));
            int selected = answers[i];
            if (selected >= 0 && selected != answer) {
                put(mistake, "picked", choices.optString(selected));
                put(mistake, "pickedExplanation", explanations.optString(selected));
            }
            mistakes.put(mistake);
        }
        return mistakes;
    }

    private void showPastQuiz(int position, JSONObject attempt) {
        bookScreen = "history";
        renderQuizResult(attempt.optInt("correct"), attempt.optInt("total"), attempt.optJSONArray("mistakes"),
                null, null, () -> showBookSettings(position));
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

    private void editQuestion(int position, int entry, Runnable goBack) {
        screen();
        bookScreen = "editor";
        editorBack = goBack;
        topBar(getString(entry < 0 ? R.string.add_question : R.string.edit_question), goBack);
        JSONArray questions = bookAt(position).optJSONArray("questions");
        JSONObject original = entry < 0 ? new JSONObject() : questions.optJSONObject(entry);
        EditText prompt = editorField(getString(R.string.prompt_label), original.optString("prompt"), false);
        prompt.setTextSize(mainFontSize(18));
        EditText[] choices = new EditText[4];
        EditText[] explanations = new EditText[4];
        JSONArray oldChoices = original.optJSONArray("choices");
        JSONArray oldExplanations = original.optJSONArray("explanations");
        for (int i = 0; i < choices.length; i++) {
            choices[i] = editorField(getString(R.string.choice_number, i + 1), oldChoices == null ? "" : oldChoices.optString(i), false);
            explanations[i] = editorField(getString(R.string.explanation_number, i + 1), oldExplanations == null ? "" : oldExplanations.optString(i), false);
            choices[i].setTextSize(mainFontSize(18));
            explanations[i].setTextSize(explanationFontSize(18));
        }
        EditText answer = editorField(getString(R.string.answer_number), entry < 0 ? "" : String.valueOf(original.optInt("answer") + 1), true);
        CheckBox learned = new CheckBox(this);
        learned.setText(R.string.learned);
        learned.setChecked(original.optBoolean("learned"));
        add(body, learned, 8);
        action(body, getString(R.string.save_item), R.style.PrimaryButton, 8, () -> {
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
            put(original, "prompt", promptText);
            put(original, "choices", choicesJson);
            put(original, "explanations", explanationsJson);
            put(original, "answer", Integer.parseInt(answerText) - 1);
            put(original, "learned", learned.isChecked());
            if (entry < 0) questions.put(original);
            saveBookChanges(bookAt(position));
            goBack.run();
        });
        if (entry >= 0) action(body, getString(R.string.delete_item), R.style.DangerButton, 8,
                () -> confirmDeleteQuestion(questions, entry, goBack));
    }

    private void startQuiz() {
        index = 0;
        picked = -1;
        correct = 0;
        deadline = 0;
        answers = new int[quiz.length];
        reversedGrades = new boolean[quiz.length];
        java.util.Arrays.fill(answers, -1);
        prepareQuizChoiceOrders();
        showQuestion();
    }

    private void prepareQuizChoiceOrders() {
        List<Integer> order = java.util.Arrays.asList(0, 1, 2, 3);
        quizChoiceOrders = new int[quiz.length * order.size()];
        for (int offset = 0; offset < quizChoiceOrders.length; offset += order.size()) {
            Collections.shuffle(order);
            for (int i = 0; i < order.size(); i++) quizChoiceOrders[offset + i] = order.get(i);
        }
    }

    private void showQuestion() {
        stopTimer();
        picked = answers[index];
        choiceOrder = java.util.Arrays.copyOfRange(quizChoiceOrders, index * 4, index * 4 + 4);
        setContentView(R.layout.activity_quiz);
        View previous = findViewById(R.id.quizPreviousButton);
        if (index > 0) {
            previous.setVisibility(View.VISIBLE);
            previous.setOnClickListener(view -> {
                index--;
                showQuestion();
            });
            reserveQuizNavigationSpace(previous);
        }
        findViewById(R.id.quizBackButton).setOnClickListener(view -> confirmExit());
        findViewById(R.id.quizFontSettingsButton).setOnClickListener(view -> showQuizFontSettings());
        ((TextView) findViewById(R.id.quizProgressText)).setText((index + 1) + " / " + quiz.length);
        ProgressBar progress = findViewById(R.id.quizProgressBar);
        progress.setMax(quiz.length);
        progress.setProgress(index + 1);

        JSONObject question = bookQuestions().optJSONObject(quiz[index]);
        TextView prompt = findViewById(R.id.quizPromptText);
        prompt.setText(question.optString("prompt"));
        prompt.setTextSize(mainFontSize(31));
        renderQuizChoices(question);

        TextView countdown = findViewById(R.id.quizTimerText);
        countdown.setVisibility(secondsPerQuestion > 0 && picked == -1 ? View.VISIBLE : View.GONE);
        if (countdown.getVisibility() == View.VISIBLE) {
            long now = SystemClock.elapsedRealtime();
            if (deadline == 0) deadline = now + secondsPerQuestion * 1000L;
            setCountdownText(countdown, deadline - now);
        }
        if (picked != -1) showQuizFeedback(question);
        resumeQuizTiming();
    }

    private void renderQuizChoices(JSONObject question) {
        int answer = question.optInt("answer");
        JSONArray choices = question.optJSONArray("choices");
        for (int i = 0; i < QUIZ_CHOICE_IDS.length; i++) {
            final int choice = choiceOrder[i];
            boolean right = picked != -1 && choice == answer;
            boolean wrong = picked == choice && choice != answer;
            Button option = findViewById(QUIZ_CHOICE_IDS[i]);
            String caption = "ABCD".charAt(i) + "    " + choices.optString(choice);
            if (right || wrong) caption += "  ·  " + getString(right ? R.string.right_label : R.string.picked_label);
            option.setText(caption);
            option.setTextSize(quizChoiceFontSize());
            option.setBackgroundResource(right ? R.drawable.bg_choice_correct
                    : wrong ? R.drawable.bg_choice_wrong : R.drawable.bg_choice_default);
            if (picked == -1) option.setOnClickListener(view -> grade(choice));
            else option.setClickable(false);
        }
    }

    private void showQuizFeedback(JSONObject question) {
        int answer = question.optInt("answer");
        LinearLayout container = findViewById(R.id.quizFeedback);
        container.removeAllViews();
        LinearLayout feedback = card(container, 12);
        JSONArray explanations = question.optJSONArray("explanations");
        for (int i = 0; i < choiceOrder.length; i++) {
            int choice = choiceOrder[i];
            if (choice != answer && choice != picked) continue;
            String explanation = explanations.optString(choice);
            if (explanation.isEmpty()) explanation = getString(R.string.no_explanation);
            label(feedback, "ABCD".charAt(i) + "   " + explanation, explanationFontSize(15),
                    choice == answer ? GREEN : RED, false, 7);
        }
        boolean gradedCorrect = isGradedCorrect(index, answer);
        if (reversedGrades[index] || picked == MARKED_WRONG) {
            label(feedback, getString(gradedCorrect ? R.string.quiz_marked_correct : R.string.quiz_marked_wrong),
                    14, gradedCorrect ? GREEN : RED, true, 10);
        }
        Button markCorrect = action(feedback, getString(R.string.quiz_mark_correct), R.style.PrimaryButton, 10,
                () -> changeQuizGrade(question, true));
        markCorrect.setEnabled(!gradedCorrect);
        markCorrect.setAlpha(gradedCorrect ? 0.55f : 1f);
        Button markWrong = action(feedback, getString(R.string.quiz_mark_wrong), R.style.DangerButton, 8,
                () -> changeQuizGrade(question, false));
        markWrong.setEnabled(gradedCorrect);
        markWrong.setAlpha(gradedCorrect ? 1f : 0.55f);

        ImageButton next = findViewById(R.id.quizNextButton);
        String actionLabel = getString(index + 1 == quiz.length ? R.string.quiz_results : R.string.quiz_next);
        next.setContentDescription(actionLabel);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) next.setTooltipText(actionLabel);
        next.setOnClickListener(view -> advanceQuiz());
        next.setVisibility(View.VISIBLE);
        reserveQuizNavigationSpace(next);
    }

    private void reserveQuizNavigationSpace(View button) {
        ScrollView quizScroll = findViewById(R.id.quizScroll);
        FrameLayout.LayoutParams buttonLayout = (FrameLayout.LayoutParams) button.getLayoutParams();
        quizScroll.setPadding(0, 0, 0, buttonLayout.height + buttonLayout.bottomMargin);
    }

    private boolean isGradedCorrect(int position, int answer) {
        return (answers[position] == answer) != reversedGrades[position];
    }

    private void changeQuizGrade(JSONObject question, boolean markCorrect) {
        if (isGradedCorrect(index, question.optInt("answer")) == markCorrect) return;
        reversedGrades[index] = !reversedGrades[index];
        correct += markCorrect ? 1 : -1;
        String gained = markCorrect ? "correct" : "incorrect";
        String lost = markCorrect ? "incorrect" : "correct";
        put(question, gained, question.optInt(gained) + 1);
        put(question, lost, Math.max(0, question.optInt(lost) - 1));
        saveBookChanges(bookAt(bookIndex));
        showQuizFeedback(question);
    }

    private void showQuizFontSettings() {
        boolean timed = picked == -1 && secondsPerQuestion > 0;
        if (timed) {
            quizSettingsOpenedAt = SystemClock.elapsedRealtime();
            stopTimer();
        }
        ScrollView currentScroll = findViewById(R.id.quizScroll);
        showDisplaySettings(() -> {}).setOnDismissListener(dialog -> {
            if (timed) {
                deadline += SystemClock.elapsedRealtime() - quizSettingsOpenedAt;
                quizSettingsOpenedAt = 0;
            }
            int scrollY = currentScroll.getScrollY();
            showQuestion();
            ScrollView updatedScroll = findViewById(R.id.quizScroll);
            updatedScroll.post(() -> updatedScroll.scrollTo(0, scrollY));
        });
    }

    private void showAnswerExplanation(LinearLayout parent, int title, String choice, String explanation, int color) {
        label(parent, getString(title) + " · " + choice, mainFontSize(15), TEXT, true, 8);
        if (explanation != null) {
            label(parent, explanation.isEmpty() ? getString(R.string.no_explanation) : explanation,
                    explanationFontSize(15), color, false, 4);
        }
    }

    private void grade(int choice) {
        if (picked != -1 || quiz == null || index >= quiz.length) return;
        stopTimer();
        picked = choice;
        deadline = 0;
        answers[index] = choice;
        JSONObject question = bookQuestions().optJSONObject(quiz[index]);
        boolean right = choice == question.optInt("answer");
        if (right) correct++;
        String counter = right ? "correct" : "incorrect";
        put(question, counter, question.optInt(counter) + 1);
        saveBookChanges(bookAt(bookIndex));
        renderQuizChoices(question);
        findViewById(R.id.quizTimerText).setVisibility(View.GONE);
        showQuizFeedback(question);
    }

    private void setCountdownText(TextView countdown, long millis) {
        countdown.setText(getString(R.string.time_seconds, (Math.max(0, millis) + 999) / 1000));
    }

    private void resumeQuizTiming() {
        if (!started || quiz == null || index >= quiz.length || quizExitDialog != null
                || quizSettingsOpenedAt != 0 || picked != -1 || secondsPerQuestion == 0 || timer != null) return;
        TextView countdown = findViewById(R.id.quizTimerText);
        long remaining = Math.max(1, deadline - SystemClock.elapsedRealtime());
        timer = new CountDownTimer(remaining, 200) {
            @Override public void onTick(long millis) { setCountdownText(countdown, millis); }
            @Override public void onFinish() { grade(-2); }
        };
        timer.start();
    }

    private void advanceQuiz() {
        if (!started || quizExitDialog != null || quiz == null || picked == -1 || index >= quiz.length) return;
        index++;
        if (index == quiz.length) {
            saveQuizHistory();
            showResult();
        } else {
            showQuestion();
        }
    }

    private void stopTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    @Override protected void onStart() {
        super.onStart();
        started = true;
        resumeQuizTiming();
    }

    @Override protected void onStop() {
        started = false;
        stopTimer();
        super.onStop();
    }

    private void showResult() {
        List<Integer> missed = new ArrayList<>();
        for (int i = 0; i < quiz.length; i++) {
            JSONObject question = bookQuestions().optJSONObject(quiz[i]);
            if (!isGradedCorrect(i, question.optInt("answer"))) missed.add(quiz[i]);
        }
        renderQuizResult(correct, quiz.length, quizMistakes(), this::startQuiz, missed.isEmpty() ? null : () -> {
            quiz = new int[missed.size()];
            for (int i = 0; i < missed.size(); i++) quiz[i] = missed.get(i);
            startQuiz();
        }, () -> showQuizSetup(bookIndex));
    }

    private void renderQuizResult(int score, int total, JSONArray mistakes, Runnable retry, Runnable review, Runnable back) {
        stopTimer();
        setContentView(R.layout.activity_quiz_result);
        int rate = total == 0 ? 0 : Math.round(score * 100f / total);
        ((TextView) findViewById(R.id.resultSummaryText)).setText(getString(R.string.quiz_score, score, total) + " · " + rate + "%");
        findViewById(R.id.noWrongText).setVisibility(mistakes.length() == 0 ? View.VISIBLE : View.GONE);
        ListView wrong = findViewById(R.id.wrongAnswerList);
        wrong.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return mistakes.length(); }
            @Override public JSONObject getItem(int position) { return mistakes.optJSONObject(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View view, ViewGroup parent) {
                LinearLayout row = column();
                row.setBackgroundResource(R.drawable.bg_card);
                JSONObject mistake = getItem(position);
                label(row, mistake.optString("prompt"), mainFontSize(16), TEXT, true, 0);
                showAnswerExplanation(row, R.string.right_label, mistake.optString("answer"),
                        mistake.optString("explanation"), GREEN);
                String selected = mistake.optString("picked");
                if (!selected.isEmpty()) {
                    showAnswerExplanation(row, R.string.picked_label, selected,
                            mistake.optString("pickedExplanation", null), RED);
                }
                return row;
            }
        });
        bindSettingsAction(R.id.reviewWrongButton, review != null, review);
        bindSettingsAction(R.id.retryQuizButton, retry != null, retry);
        Button backButton = findViewById(R.id.backToBookButton);
        backButton.setText(quiz == null ? R.string.book_settings : R.string.quiz_settings);
        backButton.setOnClickListener(view -> back.run());
    }

    private void confirmExit() {
        quizExitDialog = new AlertDialog.Builder(this).setMessage(R.string.quiz_exit)
                .setNegativeButton(R.string.quiz_continue, null)
                .setPositiveButton(R.string.quiz_end, (dialog, which) -> showQuizSetup(bookIndex)).create();
        quizExitDialog.setOnDismissListener(dialog -> {
            quizExitDialog = null;
            resumeQuizTiming();
        });
        quizExitDialog.show();
    }

    @Override public void onBackPressed() {
        if (drawerLayer != null) closeDrawer(true);
        else if (importScreen) {
            if (importing) return;
            importScreen = false;
            importPreview = null;
            importArchive = null;
            importUri = null;
            if (updateBook >= 0) showBookSettings(updateBook);
            else showLibrary();
        }
        else if (quiz != null && index < quiz.length) confirmExit();
        else if (quiz != null) showQuizSetup(bookIndex);
        else if (bookIndex >= 0 && "editor".equals(bookScreen) && editorBack != null) editorBack.run();
        else if (bookIndex >= 0 && "history".equals(bookScreen)) showBookSettings(bookIndex);
        else if (bookIndex >= 0 && "settings".equals(bookScreen)) showQuizSetup(bookIndex);
        else if (bookIndex >= 0 || unit > 0) showLibrary();
        else if (homePage == 1 && grammarSelecting) cancelSelection(true);
        else if (homePage == 0 && selecting) cancelSelection(false);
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

    private LinearLayout topBar(String title, Runnable back) {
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
        return header;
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

    private Button action(LinearLayout parent, String value, int style, int top, Runnable callback) {
        Button button = new Button(this, null, 0, style);
        button.setText(value);
        button.setOnClickListener(view -> callback.run());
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
