package com.baltdh.dailyoffice;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int REQUEST_RECEIPT_IMAGE = 431;
    private static final int REQUEST_EXPORT_CSV = 432;
    private static final int REQUEST_CAPTURE_PHOTO = 433;
    private static final int HISTORY_PAGE_SIZE = 50;
    private static final int RECENT_ENTRIES = 4;

    private static final int PAGE_HOME = 0;
    private static final int PAGE_ENTRY = 1;
    private static final int PAGE_HISTORY = 2;

    // Equivale ao teto de R$ 33.750,00 que o aplicativo exibia para 2026.
    private static final int DEFAULT_OPENING_YEAR = 2026;
    private static final int DEFAULT_OPENING_MONTH = 8;

    private Ui ui;
    private EntryStore store;
    private ReceiptImages images;
    private SharedPreferences settings;
    private TextRecognizer textRecognizer;

    private final ScrollView[] pages = new ScrollView[3];
    private final LinearLayout[] tabs = new LinearLayout[3];
    private int currentPage = PAGE_HOME;

    private TextView resultView, revenueView, expenseView, receivableView, payableView;
    private TextView personalIncomeView, personalExpenseView, contributionView;
    private TextView meiTitleView, meiUsedView, meiRemainingView;
    private ProgressBar meiProgress;
    private LinearLayout recentContainer;

    private EditText descriptionInput, amountInput, paymentInput, detailsInput;
    private Spinner kindInput;
    private Button dateButton;
    private CheckBox pendingInput;
    private LocalDate entryDate = LocalDate.now();

    private LinearLayout receiptCard, receiptImageChoices;
    private ImageView receiptImagePreview;
    private TextView receiptPreview, receiptRawText;
    private Button receiptRawToggle, scannedOptionButton, originalOptionButton;
    private boolean showingOriginalReceipt;
    private Uri cameraPhotoUri, currentReceiptUri;
    private File cameraPhotoFile;
    private Bitmap currentReceiptBitmap, currentScannedBitmap;
    /** Identifica a leitura em curso; um OCR que termina depois de outra foto ou de salvar é ignorado. */
    private int scanGeneration;

    private EditText searchInput;
    private final List<Button> filterChips = new ArrayList<>();
    private LinearLayout historyContainer;
    private Button historyLoadMoreButton;
    private String historyFilter = EntryStore.FILTER_ALL;
    private String lastMonthTitle = "";
    private int historyLoadedCount;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ui = new Ui(this);
        images = new ReceiptImages(this);
        settings = getSharedPreferences("settings", MODE_PRIVATE);
        store = new EntryStore(this);
        useReadableSystemBars();
        if (state != null) {
            cameraPhotoUri = parseUri(state.getString("camera_photo_uri"));
            currentReceiptUri = parseUri(state.getString("receipt_image_uri"));
            String path = state.getString("camera_photo_path");
            if (path != null) cameraPhotoFile = new File(path);
            entryDate = LocalDate.parse(state.getString("entry_date"));
            historyFilter = state.getString("history_filter");
            currentPage = state.getInt("page");
        }
        buildScreen();
        if (currentReceiptUri != null) {
            showReceiptImage(currentReceiptUri);
            receiptPreview.setText("Confira os dados abaixo antes de salvar.");
        }
        showPage(currentPage);
        refreshAll();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (cameraPhotoUri != null) out.putString("camera_photo_uri", cameraPhotoUri.toString());
        if (currentReceiptUri != null) out.putString("receipt_image_uri", currentReceiptUri.toString());
        if (cameraPhotoFile != null) out.putString("camera_photo_path", cameraPhotoFile.getAbsolutePath());
        out.putString("entry_date", entryDate.toString());
        out.putString("history_filter", historyFilter);
        out.putInt("page", currentPage);
    }

    private static Uri parseUri(String value) { return value == null ? null : Uri.parse(value); }

    @SuppressWarnings("deprecation")
    private void useReadableSystemBars() {
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        getWindow().getDecorView().setSystemUiVisibility(night ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }

    // ---------------------------------------------------------------- Estrutura da tela

    private void buildScreen() {
        LinearLayout screen = ui.column();
        screen.setBackgroundColor(ui.color(R.color.background));
        FrameLayout content = new FrameLayout(this);
        pages[PAGE_HOME] = page(buildHome());
        pages[PAGE_ENTRY] = page(buildEntry());
        pages[PAGE_HISTORY] = page(buildHistory());
        for (ScrollView page : pages) content.addView(page, new FrameLayout.LayoutParams(-1, -1));
        screen.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout navigation = buildNavigation();
        screen.addView(navigation);
        keepClearOfSystemBars(screen, navigation);
        setContentView(screen);
    }

    private ScrollView page(LinearLayout body) {
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        body.setPadding(ui.dp(18), ui.dp(20), ui.dp(18), ui.dp(24));
        scroll.addView(body);
        return scroll;
    }

    private LinearLayout buildNavigation() {
        LinearLayout bar = ui.row();
        bar.setBackgroundColor(ui.color(R.color.surface));
        bar.setElevation(ui.dp(12));
        tabs[PAGE_HOME] = tab(R.id.tab_home, "Início", R.drawable.ic_home, v -> showPage(PAGE_HOME));
        tabs[PAGE_ENTRY] = tab(R.id.tab_entry, "Lançar", R.drawable.ic_add, v -> showPage(PAGE_ENTRY));
        tabs[PAGE_HISTORY] = tab(R.id.tab_history, "Histórico", R.drawable.ic_history, v -> showPage(PAGE_HISTORY));
        LinearLayout scan = tab(R.id.tab_scan, "Escanear", R.drawable.ic_camera, v -> captureReceiptPhoto());
        scan.setContentDescription("Tirar foto do comprovante");
        paintTab(scan, R.color.primary, R.color.on_primary, R.color.primary);
        bar.addView(tabs[PAGE_HOME], ui.share(0));
        bar.addView(tabs[PAGE_ENTRY], ui.share(0));
        bar.addView(scan, ui.share(0));
        bar.addView(tabs[PAGE_HISTORY], ui.share(0));
        return bar;
    }

    private LinearLayout tab(int id, String label, int icon, View.OnClickListener action) {
        LinearLayout tab = ui.column();
        tab.setId(id);
        tab.setGravity(Gravity.CENTER_HORIZONTAL);
        tab.setPadding(0, ui.dp(8), 0, ui.dp(8));
        ImageView image = ui.icon(icon, R.color.muted);
        image.setPadding(0, ui.dp(4), 0, ui.dp(4));
        tab.addView(image, new LinearLayout.LayoutParams(ui.dp(56), ui.dp(32)));
        TextView caption = ui.text(label, 12, R.color.muted, true);
        caption.setPadding(0, ui.dp(3), 0, 0);
        caption.setGravity(Gravity.CENTER);
        tab.addView(caption);
        tab.setOnClickListener(action);
        return tab;
    }

    private void paintTab(LinearLayout tab, int pill, int icon, int caption) {
        ImageView image = (ImageView) tab.getChildAt(0);
        image.setBackground(pill == 0 ? null : ui.rounded(pill, 16));
        image.setImageTintList(ColorStateList.valueOf(ui.color(icon)));
        ((TextView) tab.getChildAt(1)).setTextColor(ui.color(caption));
    }

    private void showPage(int page) {
        if (page != currentPage) hideKeyboard();
        currentPage = page;
        for (int i = 0; i < pages.length; i++) {
            boolean active = i == page;
            pages[i].setVisibility(active ? View.VISIBLE : View.GONE);
            paintTab(tabs[i], active ? R.color.primary_soft : 0,
                    active ? R.color.primary : R.color.muted, active ? R.color.primary : R.color.muted);
            tabs[i].setSelected(active);
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (currentPage != PAGE_HOME) showPage(PAGE_HOME);
        else super.onBackPressed();
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(focused.getWindowToken(), 0);
        focused.clearFocus();
    }

    /** No Android 15 o conteúdo vai de borda a borda: é preciso desviar das barras e do teclado. */
    @SuppressWarnings("deprecation")
    private void keepClearOfSystemBars(View screen, View navigation) {
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            int left, top, right, bottom;
            int keyboard = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left; top = bars.top; right = bars.right; bottom = bars.bottom;
                keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            boolean typing = keyboard > bottom;
            navigation.setVisibility(typing ? View.GONE : View.VISIBLE);
            navigation.setPadding(0, 0, 0, bottom);
            view.setPadding(left, top, right, typing ? keyboard : 0);
            return insets;
        });
    }

    private void addPageTitle(LinearLayout root, String title, String subtitle) {
        root.addView(ui.text(title, 26, R.color.ink, true));
        root.addView(ui.text(subtitle, 14, R.color.muted, false), ui.below(2));
    }

    // ---------------------------------------------------------------- Início

    private LinearLayout buildHome() {
        LinearLayout root = ui.column();
        addPageTitle(root, "DailyOffice", "Seu negócio e suas contas em ordem.");

        LinearLayout hero = ui.column();
        hero.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        hero.setBackground(ui.hero());
        hero.addView(ui.text("Resultado da empresa", 14, R.color.on_hero_muted, false));
        resultView = ui.text("", 32, R.color.on_hero, true);
        resultView.setId(R.id.text_result);
        hero.addView(resultView, ui.below(2));
        LinearLayout split = ui.row();
        revenueView = ui.text("", 16, R.color.on_hero, true);
        expenseView = ui.text("", 16, R.color.on_hero, true);
        split.addView(metric("Receitas", revenueView, R.color.on_hero_muted), ui.share(0));
        split.addView(metric("Despesas", expenseView, R.color.on_hero_muted), ui.share(12));
        hero.addView(split, ui.below(16));
        root.addView(hero, ui.below(18));

        LinearLayout open = ui.row();
        receivableView = ui.text("", 18, R.color.positive, true);
        payableView = ui.text("", 18, R.color.negative, true);
        open.addView(openTile("A receber", receivableView), ui.share(0));
        open.addView(openTile("A pagar", payableView), ui.share(12));
        root.addView(open, ui.below(12));

        LinearLayout mei = ui.card();
        LinearLayout meiHeader = ui.row();
        meiTitleView = ui.text("", 17, R.color.ink, true);
        meiHeader.addView(meiTitleView, ui.share(0));
        Button adjust = ui.softButton("Ajustar");
        adjust.setContentDescription("Ajustar mês de abertura do MEI");
        adjust.setOnClickListener(v -> editMeiOpening());
        meiHeader.addView(adjust, new LinearLayout.LayoutParams(-2, ui.dp(48)));
        mei.addView(meiHeader);
        meiUsedView = ui.text("", 15, R.color.ink, false);
        meiUsedView.setId(R.id.text_mei);
        mei.addView(meiUsedView, ui.below(8));
        meiProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        meiProgress.setMax(1000);
        mei.addView(meiProgress, ui.below(4));
        meiRemainingView = ui.text("", 14, R.color.muted, true);
        mei.addView(meiRemainingView, ui.below(4));
        root.addView(mei, ui.below(12));

        LinearLayout personal = ui.card();
        personal.addView(ui.text("Contas pessoais", 17, R.color.ink, true));
        personalIncomeView = addLine(personal, "Receitas");
        personalExpenseView = addLine(personal, "Despesas");
        contributionView = addLine(personal, "Aportes na empresa");
        root.addView(personal, ui.below(12));

        LinearLayout recentHeader = ui.row();
        recentHeader.addView(ui.text("Últimos lançamentos", 18, R.color.ink, true), ui.share(0));
        Button all = ui.softButton("Ver todos");
        all.setOnClickListener(v -> showPage(PAGE_HISTORY));
        recentHeader.addView(all, new LinearLayout.LayoutParams(-2, ui.dp(48)));
        root.addView(recentHeader, ui.below(20));
        recentContainer = ui.column();
        root.addView(recentContainer, ui.below(4));

        root.addView(ui.text("Resultado = receitas − despesas da empresa, incluindo valores em aberto. "
                + "Aportes e transferências não contam como faturamento. "
                + "Este resumo não substitui a apuração fiscal.", 12, R.color.muted, false), ui.below(16));
        return root;
    }

    private LinearLayout metric(String label, TextView value, int labelColor) {
        LinearLayout box = ui.column();
        box.addView(ui.text(label, 13, labelColor, false));
        box.addView(value, ui.below(2));
        return box;
    }

    private LinearLayout openTile(String label, TextView value) {
        LinearLayout tile = ui.card();
        tile.addView(metric(label, value, R.color.muted));
        tile.setOnClickListener(v -> {
            searchInput.setText("");
            selectFilter(EntryStore.FILTER_PENDING);
            showPage(PAGE_HISTORY);
        });
        return tile;
    }

    private TextView addLine(LinearLayout card, String label) {
        LinearLayout line = ui.row();
        line.addView(ui.text(label, 14, R.color.muted, false), ui.share(0));
        TextView value = ui.text("", 15, R.color.ink, true);
        line.addView(value);
        card.addView(line, ui.below(10));
        return value;
    }

    private void refreshAll() {
        long revenue = store.sum(EntryKind.BUSINESS_REVENUE);
        long expenses = safeAdd(store.sum(EntryKind.BUSINESS_EXPENSE),
                store.sum(EntryKind.BUSINESS_EXPENSE_PERSONAL));
        resultView.setText(money(revenue - expenses));
        revenueView.setText(money(revenue));
        expenseView.setText(money(expenses));
        receivableView.setText(money(store.sumPending(true)));
        payableView.setText(money(store.sumPending(false)));
        personalIncomeView.setText(money(store.sum(EntryKind.PERSONAL_REVENUE)));
        personalExpenseView.setText(money(store.sum(EntryKind.PERSONAL_EXPENSE)));
        contributionView.setText(money(store.sum(EntryKind.CONTRIBUTION)));
        refreshMei();

        recentContainer.removeAllViews();
        List<EntryStore.Entry> recent = store.find(EntryStore.FILTER_ALL, "", 0, RECENT_ENTRIES);
        for (EntryStore.Entry entry : recent) recentContainer.addView(entryRow(entry), ui.below(8));
        if (recent.isEmpty()) {
            recentContainer.addView(emptyState("Nenhum lançamento ainda",
                    "Fotografe um comprovante ou registre o primeiro valor.", true), ui.below(8));
        }
        refreshHistory();
    }

    private int openingYear() { return settings.getInt("mei_opening_year", DEFAULT_OPENING_YEAR); }
    private int openingMonth() { return settings.getInt("mei_opening_month", DEFAULT_OPENING_MONTH); }

    private void refreshMei() {
        int year = LocalDate.now().getYear();
        long limit = MeiLimit.forYear(year, openingYear(), openingMonth());
        long revenue = store.businessRevenue(year);
        int used = MeiLimit.usedPerMille(revenue, limit);
        int color = used >= 1000 ? R.color.negative : used >= 800 ? R.color.warning : R.color.primary;
        meiTitleView.setText("Limite MEI " + year);
        meiUsedView.setText(money(revenue) + " de " + money(limit));
        meiProgress.setProgress(used);
        meiProgress.setProgressTintList(ColorStateList.valueOf(ui.color(color)));
        meiRemainingView.setText(revenue > limit
                ? "Limite ultrapassado em " + money(revenue - limit)
                : "Restam " + money(limit - revenue) + "  •  " + used / 10 + "% usado");
        meiRemainingView.setTextColor(ui.color(used >= 800 ? color : R.color.muted));
    }

    private void editMeiOpening() {
        LocalDate today = LocalDate.now();
        String[] months = new String[12];
        for (int i = 0; i < 12; i++) months[i] = EntryDate.monthName(i + 1);
        NumberPicker month = new NumberPicker(this);
        month.setMinValue(1);
        month.setMaxValue(12);
        month.setDisplayedValues(months);
        month.setValue(openingMonth());
        NumberPicker year = new NumberPicker(this);
        year.setMinValue(2009);
        year.setMaxValue(Math.max(today.getYear(), openingYear()));
        year.setWrapSelectorWheel(false);
        year.setValue(openingYear());
        LinearLayout pickers = ui.row();
        pickers.setGravity(Gravity.CENTER);
        pickers.addView(month);
        pickers.addView(year);
        new AlertDialog.Builder(this)
                .setTitle("Quando o MEI foi aberto?")
                .setMessage("No ano de abertura o limite é proporcional aos meses de atividade. "
                        + "Nos anos seguintes vale o teto anual completo.")
                .setView(pickers)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    // Aplica também um número que ainda esteja sendo digitado no seletor.
                    month.clearFocus();
                    year.clearFocus();
                    settings.edit().putInt("mei_opening_month", month.getValue())
                            .putInt("mei_opening_year", year.getValue()).apply();
                    refreshMei();
                })
                .show();
    }

    // ---------------------------------------------------------------- Lançar

    private LinearLayout buildEntry() {
        LinearLayout root = ui.column();
        addPageTitle(root, "Novo lançamento", "Leia um comprovante ou preencha os campos.");

        LinearLayout sources = ui.row();
        Button camera = ui.primaryButton("Fotografar");
        camera.setOnClickListener(v -> captureReceiptPhoto());
        Button gallery = ui.softButton("Galeria");
        gallery.setOnClickListener(v -> openReceiptPicker());
        sources.addView(camera, ui.share(0));
        sources.addView(gallery, ui.share(10));
        root.addView(sources, ui.below(16));
        root.addView(ui.text("A leitura é feita no próprio aparelho. Nada é enviado.",
                12, R.color.muted, false), ui.below(8));

        root.addView(buildReceiptCard(), ui.below(14));

        LinearLayout form = ui.card();
        kindInput = new Spinner(this);
        kindInput.setId(R.id.input_kind);
        kindInput.setAdapter(ui.choices(EntryKind.all()));
        kindInput.setBackground(ui.dropdown());
        kindInput.setMinimumHeight(ui.dp(50));
        addLabelled(form, "Tipo", kindInput, 0);
        amountInput = ui.field(R.id.input_amount, "0,00", InputType.TYPE_CLASS_NUMBER);
        // O teclado decimal padrão recusa a vírgula; aqui os dois separadores são aceitos.
        amountInput.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        amountInput.setTextSize(22);
        addLabelled(form, "Valor (R$)", amountInput, 14);
        descriptionInput = ui.field(R.id.input_description, "Ex.: Mercado Central",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        addLabelled(form, "Descrição ou estabelecimento", descriptionInput, 14);
        dateButton = ui.softButton("");
        dateButton.setOnClickListener(v -> pickDate());
        addLabelled(form, "Data", dateButton, 14);
        setEntryDate(entryDate);
        paymentInput = ui.field(R.id.input_payment, "Pix, débito, crédito…",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        addLabelled(form, "Forma de pagamento (opcional)", paymentInput, 14);
        detailsInput = ui.field(R.id.input_details, "Itens da compra ou observações",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        detailsInput.setSingleLine(false);
        detailsInput.setMinLines(2);
        detailsInput.setMaxLines(8);
        detailsInput.setGravity(Gravity.TOP | Gravity.START);
        addLabelled(form, "Detalhes (opcional)", detailsInput, 14);
        pendingInput = new CheckBox(this);
        pendingInput.setId(R.id.input_pending);
        pendingInput.setTextSize(15);
        pendingInput.setTextColor(ui.color(R.color.ink));
        pendingInput.setMinHeight(ui.dp(48));
        form.addView(pendingInput, ui.below(10));
        kindInput.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updatePendingOption();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        updatePendingOption();
        Button save = ui.primaryButton("Salvar lançamento");
        save.setId(R.id.button_save);
        save.setTextSize(16);
        save.setMinHeight(ui.dp(54));
        save.setOnClickListener(v -> saveEntry(true));
        form.addView(save, ui.below(12));
        root.addView(form, ui.below(14));
        return root;
    }

    private void addLabelled(LinearLayout form, String label, View input, int top) {
        TextView caption = ui.text(label, 13, R.color.muted, true);
        if (input.getId() != View.NO_ID) caption.setLabelFor(input.getId());
        form.addView(caption, ui.below(top));
        form.addView(input, ui.below(6));
    }

    private String selectedKind() { return String.valueOf(kindInput.getSelectedItem()); }

    private void updatePendingOption() {
        String kind = selectedKind();
        pendingInput.setVisibility(EntryKind.canBePending(kind) ? View.VISIBLE : View.GONE);
        pendingInput.setText(EntryKind.isRevenue(kind) ? "Ainda não recebi este valor" : "Ainda não paguei este valor");
    }

    private void pickDate() {
        new DatePickerDialog(this, (view, year, month, day) -> setEntryDate(LocalDate.of(year, month + 1, day)),
                entryDate.getYear(), entryDate.getMonthValue() - 1, entryDate.getDayOfMonth()).show();
    }

    private void setEntryDate(LocalDate date) {
        entryDate = date;
        dateButton.setText(EntryDate.formatDay(date) + (date.equals(LocalDate.now()) ? "  (hoje)" : ""));
    }

    /** @param withReceipt false quando a pessoa aceitou salvar sem a imagem, que não pôde ser copiada. */
    private void saveEntry(boolean withReceipt) {
        String description = descriptionInput.getText().toString().trim();
        final long cents;
        try { cents = BrazilianMoney.parseToCents(amountInput.getText().toString()); }
        catch (IllegalArgumentException ex) {
            showFieldError(amountInput, "Informe um valor como 12,50 ou 1.234,56");
            return;
        }
        if (description.isEmpty()) { showFieldError(descriptionInput, "Informe uma descrição"); return; }

        String kind = selectedKind();
        ContentValues values = new ContentValues();
        values.put("kind", kind);
        values.put("amount", cents);
        values.put("description", description);
        values.put("payment_method", paymentInput.getText().toString().trim());
        values.put("purchase_details", detailsInput.getText().toString().trim());
        values.put("created_at", System.currentTimeMillis());
        values.put("entry_date", entryDate.toString());
        values.put("pending", EntryKind.canBePending(kind) && pendingInput.isChecked() ? 1 : 0);

        File original = null, scanned = null;
        if (withReceipt && currentReceiptUri != null) {
            try {
                original = images.saveOriginal(currentReceiptUri);
                values.put("receipt_original_path", original.getAbsolutePath());
                if (currentScannedBitmap != null) {
                    scanned = images.saveScanned(currentScannedBitmap);
                    values.put("receipt_scanned_path", scanned.getAbsolutePath());
                    // Keep the legacy field populated so older app code can still locate a receipt.
                    values.put("receipt_image_path", scanned.getAbsolutePath());
                }
            } catch (IOException | RuntimeException ex) {
                deleteQuietly(original);
                new AlertDialog.Builder(this)
                        .setTitle("Não consegui guardar a imagem")
                        .setMessage("O lançamento ainda não foi salvo. Você pode salvar sem o comprovante "
                                + "ou voltar e fotografar de novo.")
                        .setNegativeButton("Voltar", null)
                        .setPositiveButton("Salvar sem imagem", (dialog, which) -> saveEntry(false))
                        .show();
                return;
            }
        }
        try {
            store.insert(values);
        } catch (RuntimeException ex) {
            deleteQuietly(original);
            deleteQuietly(scanned);
            toast("Não foi possível salvar o lançamento.");
            return;
        }
        clearForm();
        refreshAll();
        toast(original != null ? "Lançamento e comprovante salvos." : "Lançamento salvo.");
    }

    private void showFieldError(EditText field, String message) {
        field.setError(message);
        field.requestFocus();
    }

    private static void deleteQuietly(File file) { if (file != null) file.delete(); }

    private void clearForm() {
        hideKeyboard();
        clearReceipt();
        for (EditText field : new EditText[]{descriptionInput, amountInput, paymentInput, detailsInput}) {
            field.setText("");
            field.setError(null);
        }
        kindInput.setSelection(0);
        pendingInput.setChecked(false);
        setEntryDate(LocalDate.now());
        pages[PAGE_ENTRY].scrollTo(0, 0);
    }

    // ---------------------------------------------------------------- Comprovante

    private LinearLayout buildReceiptCard() {
        receiptCard = ui.card();
        receiptCard.setVisibility(View.GONE);
        LinearLayout header = ui.row();
        header.addView(ui.text("Comprovante", 17, R.color.ink, true), ui.share(0));
        Button discard = ui.button("Descartar", R.color.negative_soft, R.color.negative);
        discard.setOnClickListener(v -> clearReceipt());
        header.addView(discard, new LinearLayout.LayoutParams(-2, ui.dp(48)));
        receiptCard.addView(header);
        receiptImagePreview = new ImageView(this);
        receiptImagePreview.setAdjustViewBounds(true);
        receiptImagePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        receiptImagePreview.setMaxHeight(ui.dp(300));
        receiptImagePreview.setBackground(ui.rounded(R.color.field, 14));
        receiptImagePreview.setOnClickListener(v -> showReceiptFullScreen());
        receiptCard.addView(receiptImagePreview, ui.below(10));
        receiptImageChoices = ui.row();
        scannedOptionButton = ui.softButton("Digitalizada");
        originalOptionButton = ui.softButton("Foto original");
        scannedOptionButton.setOnClickListener(v -> setReceiptPreviewMode(false));
        originalOptionButton.setOnClickListener(v -> setReceiptPreviewMode(true));
        receiptImageChoices.addView(scannedOptionButton, ui.share(0));
        receiptImageChoices.addView(originalOptionButton, ui.share(8));
        receiptCard.addView(receiptImageChoices, ui.below(10));
        receiptPreview = ui.text("", 14, R.color.ink, false);
        receiptPreview.setLineSpacing(ui.dp(3), 1);
        receiptCard.addView(receiptPreview, ui.below(12));
        receiptRawToggle = ui.softButton("Ver texto reconhecido");
        receiptRawToggle.setOnClickListener(v -> showRawText(receiptRawText.getVisibility() != View.VISIBLE));
        receiptCard.addView(receiptRawToggle, ui.below(10));
        receiptRawText = ui.text("", 13, R.color.muted, false);
        receiptRawText.setTextIsSelectable(true);
        receiptCard.addView(receiptRawText, ui.below(10));
        setRawText("");
        return receiptCard;
    }

    private void setRawText(String raw) {
        receiptRawText.setText(raw);
        receiptRawToggle.setVisibility(raw.isEmpty() ? View.GONE : View.VISIBLE);
        showRawText(false);
    }

    private void showRawText(boolean visible) {
        receiptRawText.setVisibility(visible ? View.VISIBLE : View.GONE);
        receiptRawToggle.setText(visible ? "Ocultar texto reconhecido" : "Ver texto reconhecido");
    }

    private void captureReceiptPhoto() {
        File previousFile = cameraPhotoFile;
        Uri previousUri = cameraPhotoUri;
        try {
            cameraPhotoFile = File.createTempFile("dailyoffice_receipt_", ".jpg", getCacheDir());
            cameraPhotoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", cameraPhotoFile);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhotoUri);
            // Some camera apps require ClipData as well as URI grant flags for EXTRA_OUTPUT.
            intent.setClipData(ClipData.newUri(getContentResolver(), "DailyOffice photo", cameraPhotoUri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_CAPTURE_PHOTO);
            // A foto anterior só é apagada se não for a que está anexada ao formulário.
            if (previousUri != null && !previousUri.equals(currentReceiptUri)) deleteQuietly(previousFile);
        } catch (IOException | RuntimeException ex) {
            deleteQuietly(cameraPhotoFile);
            cameraPhotoFile = previousFile;
            cameraPhotoUri = previousUri;
            toast(ex instanceof ActivityNotFoundException
                    ? "Nenhum aplicativo de câmera disponível." : "Não foi possível abrir a câmera.");
        }
    }

    private void openReceiptPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQUEST_RECEIPT_IMAGE);
        } catch (ActivityNotFoundException ex) {
            toast("Nenhum seletor de imagens disponível.");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE_PHOTO) {
            handleCapture(resultCode, data);
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode == REQUEST_EXPORT_CSV) writeCsvExport(data.getData());
        if (requestCode == REQUEST_RECEIPT_IMAGE) processReceiptImage(data.getData());
    }

    private void handleCapture(int resultCode, Intent data) {
        if (resultCode != RESULT_OK) {
            deleteQuietly(cameraPhotoFile);
            toast("Foto cancelada.");
            return;
        }
        if (cameraPhotoFile == null || cameraPhotoUri == null) {
            toast("Não consegui localizar a foto. Tente novamente.");
            return;
        }
        if (cameraPhotoFile.length() == 0L) {
            // Alguns aplicativos ignoram EXTRA_OUTPUT e devolvem só a miniatura.
            Object extra = data != null && data.getExtras() != null ? data.getExtras().get("data") : null;
            if (!(extra instanceof Bitmap)) {
                toast("A câmera não entregou a foto. Tente novamente ou use a Galeria.");
                return;
            }
            try (FileOutputStream output = new FileOutputStream(cameraPhotoFile)) {
                ((Bitmap) extra).compress(Bitmap.CompressFormat.JPEG, 95, output);
            } catch (IOException ex) {
                toast("Não consegui gravar a foto. Tente novamente ou use a Galeria.");
                return;
            }
        }
        processReceiptImage(cameraPhotoUri);
    }

    void processReceiptImage(Uri uri) {
        showPage(PAGE_ENTRY);
        final int generation = ++scanGeneration;
        currentReceiptUri = uri;
        showReceiptImage(uri);
        // A new scan replaces previous suggestions so an old payment method or amount is never reused accidentally.
        for (EditText field : new EditText[]{descriptionInput, amountInput, paymentInput, detailsInput}) field.setText("");
        setEntryDate(LocalDate.now());
        setRawText("");
        receiptPreview.setText("Lendo o comprovante…");
        pages[PAGE_ENTRY].post(() -> pages[PAGE_ENTRY].smoothScrollTo(0, receiptCard.getTop() - ui.dp(12)));
        try {
            if (textRecognizer == null) textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            textRecognizer.process(InputImage.fromFilePath(this, uri))
                    .addOnSuccessListener(text -> {
                        if (generation != scanGeneration || isDestroyed()) return;
                        String recognized = structuredText(text);
                        if (recognized.trim().isEmpty()) {
                            receiptPreview.setText("Não encontrei texto legível. Enquadre a nota inteira, "
                                    + "aproxime a câmera e melhore a iluminação, ou preencha os campos abaixo.");
                        } else {
                            applyReceiptResult(ReceiptParser.parse(recognized));
                        }
                    })
                    .addOnFailureListener(error -> {
                        if (generation != scanGeneration || isDestroyed()) return;
                        receiptPreview.setText("A leitura falhou. Tente outra foto ou preencha os campos abaixo.");
                    });
        } catch (IOException | RuntimeException ex) {
            receiptPreview.setText("Não foi possível abrir a foto para leitura. Tente outra imagem.");
        }
    }

    private static String structuredText(Text visionText) {
        List<OcrLayout.Line> lines = new ArrayList<>();
        List<Float> angles = new ArrayList<>();
        for (Text.TextBlock block : visionText.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                Rect bounds = line.getBoundingBox();
                String value = line.getText().trim();
                if (!value.isEmpty() && bounds != null) {
                    lines.add(new OcrLayout.Line(value, bounds.left, bounds.right, bounds.top, bounds.bottom));
                    angles.add(line.getAngle());
                }
            }
        }
        return lines.isEmpty() ? visionText.getText() : OcrLayout.join(lines, OcrLayout.median(angles));
    }

    private void applyReceiptResult(ReceiptParser.Result r) {
        descriptionInput.setText(r.merchantName.isEmpty() ? r.description : r.merchantName);
        paymentInput.setText(r.paymentMethod);
        detailsInput.setText(r.itemDetails);
        int kind = EntryKind.indexOf(r.suggestedKind);
        if (kind >= 0) kindInput.setSelection(kind);

        StringBuilder summary = new StringBuilder();
        if (r.hasAmount) {
            amountInput.setText(BrazilianMoney.formatCents(r.amountCents));
            summary.append("Valor: ").append(money(r.amountCents))
                    .append("  (confiança ").append(r.confidence.toLowerCase(java.util.Locale.ROOT)).append(")\n");
        } else {
            summary.append("Não encontrei um total confiável. Preencha o valor.\n");
        }
        LocalDate date = EntryDate.parseReceipt(r.purchaseDate);
        // Uma data futura é erro de leitura; nesse caso fica a de hoje.
        if (date != null && !date.isAfter(LocalDate.now())) {
            setEntryDate(date);
            summary.append("Data da compra: ").append(r.purchaseDate).append('\n');
        }
        if (!r.documentType.isEmpty()) summary.append("Documento: ").append(r.documentType).append('\n');
        summary.append("Confira os campos antes de salvar.");
        receiptPreview.setText(summary);
        setRawText(r.rawText.trim());
    }

    private void showReceiptImage(Uri uri) {
        receiptCard.setVisibility(View.VISIBLE);
        recycleReceiptBitmaps();
        try {
            currentReceiptBitmap = images.decode(uri, 2400);
            currentScannedBitmap = ReceiptImages.createScannedCopy(currentReceiptBitmap);
            setReceiptPreviewMode(false);
        } catch (IOException | RuntimeException ex) {
            recycleReceiptBitmaps();
            toast("Não foi possível exibir a imagem.");
        }
        int visibility = currentScannedBitmap == null ? View.GONE : View.VISIBLE;
        receiptImagePreview.setVisibility(visibility);
        receiptImageChoices.setVisibility(visibility);
    }

    private void recycleReceiptBitmaps() {
        receiptImagePreview.setImageDrawable(null);
        if (currentReceiptBitmap != null) currentReceiptBitmap.recycle();
        if (currentScannedBitmap != null) currentScannedBitmap.recycle();
        currentReceiptBitmap = null;
        currentScannedBitmap = null;
    }

    /** Releases the source image so it cannot be attached to the next entry by accident. */
    private void clearReceipt() {
        scanGeneration++;
        deleteQuietly(cameraPhotoFile);
        cameraPhotoFile = null;
        cameraPhotoUri = null;
        currentReceiptUri = null;
        recycleReceiptBitmaps();
        setRawText("");
        receiptCard.setVisibility(View.GONE);
    }

    private void setReceiptPreviewMode(boolean original) {
        showingOriginalReceipt = original;
        receiptImagePreview.setImageBitmap(original ? currentReceiptBitmap : currentScannedBitmap);
        receiptImagePreview.setContentDescription(original
                ? "Foto original do comprovante. Toque para ampliar."
                : "Cópia digitalizada em alto contraste. Toque para ampliar.");
        ui.paintChoice(scannedOptionButton, !original);
        ui.paintChoice(originalOptionButton, original);
    }

    private void showReceiptFullScreen() {
        Bitmap selected = showingOriginalReceipt ? currentReceiptBitmap : currentScannedBitmap;
        if (selected != null) {
            showReceiptBitmapDialog(selected, showingOriginalReceipt ? "Foto original" : "Cópia digitalizada");
        }
    }

    private void showSavedReceipt(String path, String title) {
        File file = new File(path);
        if (!file.isFile()) {
            toast("O arquivo deste comprovante não está disponível.");
            return;
        }
        try {
            showReceiptBitmapDialog(images.decode(Uri.fromFile(file), 3000), title);
        } catch (IOException | RuntimeException ex) {
            toast("Não foi possível abrir o comprovante salvo.");
        }
    }

    private void showReceiptBitmapDialog(Bitmap bitmap, String title) {
        ImageView enlarged = new ImageView(this);
        enlarged.setAdjustViewBounds(true);
        enlarged.setImageBitmap(bitmap);
        ScrollView viewer = new ScrollView(this);
        viewer.addView(enlarged, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title)
                .setView(viewer).setPositiveButton("Fechar", null).create();
        dialog.setOnDismissListener(ignored -> {
            // History images are decoded only for the dialog; release them when the user closes it.
            if (bitmap != currentReceiptBitmap && bitmap != currentScannedBitmap) bitmap.recycle();
        });
        dialog.show();
    }

    // ---------------------------------------------------------------- Histórico

    private LinearLayout buildHistory() {
        LinearLayout root = ui.column();
        LinearLayout header = ui.row();
        header.addView(ui.text("Histórico", 26, R.color.ink, true), ui.share(0));
        Button export = ui.softButton("Exportar CSV");
        export.setOnClickListener(v -> createCsvExport());
        header.addView(export, new LinearLayout.LayoutParams(-2, ui.dp(48)));
        root.addView(header);

        searchInput = ui.field(R.id.input_search, "Buscar por nome, valor ou data", InputType.TYPE_CLASS_TEXT);
        searchInput.setContentDescription("Buscar lançamentos");
        root.addView(searchInput, ui.below(14));

        LinearLayout filters = ui.row();
        for (String filter : new String[]{EntryStore.FILTER_ALL, EntryStore.FILTER_PENDING,
                EntryStore.FILTER_BUSINESS, EntryStore.FILTER_PERSONAL, EntryStore.FILTER_TRANSFER}) {
            Button chip = ui.softButton(filter);
            chip.setMinWidth(0);
            chip.setMinimumWidth(0);
            chip.setPadding(ui.dp(16), 0, ui.dp(16), 0);
            chip.setOnClickListener(v -> selectFilter(filter));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, ui.dp(48));
            params.rightMargin = ui.dp(8);
            filters.addView(chip, params);
            filterChips.add(chip);
        }
        android.widget.HorizontalScrollView filterScroll = new android.widget.HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filterScroll.addView(filters);
        root.addView(filterScroll, ui.below(10));

        historyContainer = ui.column();
        root.addView(historyContainer, ui.below(6));
        historyLoadMoreButton = ui.softButton("Carregar mais lançamentos");
        historyLoadMoreButton.setOnClickListener(v -> loadHistoryPage());
        root.addView(historyLoadMoreButton, ui.below(14));

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshHistory(); }
            @Override public void afterTextChanged(Editable e) { }
        });
        return root;
    }

    private void selectFilter(String filter) {
        historyFilter = filter;
        refreshHistory();
    }

    /** Resets the list and renders its first page. */
    private void refreshHistory() {
        for (Button chip : filterChips) ui.paintChoice(chip, chip.getText().toString().equals(historyFilter));
        historyLoadedCount = 0;
        lastMonthTitle = "";
        historyContainer.removeAllViews();
        loadHistoryPage();
    }

    private void loadHistoryPage() {
        // Pede um registro a mais só para saber se existe outra página.
        List<EntryStore.Entry> entries = store.find(historyFilter, searchInput.getText().toString(),
                historyLoadedCount, HISTORY_PAGE_SIZE + 1);
        boolean hasMore = entries.size() > HISTORY_PAGE_SIZE;
        if (hasMore) entries.remove(HISTORY_PAGE_SIZE);
        for (EntryStore.Entry entry : entries) {
            String month = EntryDate.monthTitle(entry.date);
            if (!month.equals(lastMonthTitle)) {
                historyContainer.addView(ui.text(month, 14, R.color.muted, true), ui.below(16));
                lastMonthTitle = month;
            }
            historyContainer.addView(entryRow(entry), ui.below(8));
        }
        historyLoadedCount += entries.size();
        if (historyLoadedCount == 0) {
            boolean empty = store.isEmpty();
            historyContainer.addView(empty
                    ? emptyState("Nenhum lançamento ainda", "O que você registrar aparece aqui.", true)
                    : emptyState("Nada encontrado", "Tente outra busca ou outro filtro.", false), ui.below(16));
        }
        historyLoadMoreButton.setVisibility(hasMore ? View.VISIBLE : View.GONE);
    }

    private View emptyState(String title, String message, boolean offerEntry) {
        LinearLayout card = ui.card();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(ui.badge(R.drawable.ic_history, R.color.primary_soft, R.color.primary),
                new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        TextView heading = ui.text(title, 16, R.color.ink, true);
        TextView body = ui.text(message, 14, R.color.muted, false);
        heading.setGravity(Gravity.CENTER);
        body.setGravity(Gravity.CENTER);
        card.addView(heading, ui.below(12));
        card.addView(body, ui.below(4));
        if (offerEntry) {
            Button add = ui.primaryButton("Novo lançamento");
            add.setOnClickListener(v -> showPage(PAGE_ENTRY));
            card.addView(add, ui.below(14));
        }
        return card;
    }

    private View entryRow(EntryStore.Entry entry) {
        boolean revenue = EntryKind.isRevenue(entry.kind);
        boolean expense = EntryKind.isExpense(entry.kind);
        LinearLayout row = ui.row();
        row.setPadding(ui.dp(12), ui.dp(12), ui.dp(14), ui.dp(12));
        row.setBackground(ui.ripple(ui.card().getBackground()));
        row.addView(ui.badge(revenue ? R.drawable.ic_arrow_in : expense ? R.drawable.ic_arrow_out : R.drawable.ic_transfer,
                revenue ? R.color.positive_soft : expense ? R.color.negative_soft : R.color.primary_soft,
                revenue ? R.color.positive : expense ? R.color.negative : R.color.primary),
                new LinearLayout.LayoutParams(ui.dp(42), ui.dp(42)));

        LinearLayout info = ui.column();
        TextView description = ui.text(entry.description, 15, R.color.ink, true);
        description.setMaxLines(1);
        description.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(description);
        TextView kind = ui.text(entry.kind, 13, R.color.muted, false);
        kind.setMaxLines(1);
        kind.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(kind);
        String extra = entry.date == null ? "Sem data" : EntryDate.formatDay(entry.date);
        if (!entry.scannedPath.isEmpty() || !entry.originalPath.isEmpty()) extra += "  •  com comprovante";
        info.addView(ui.text(extra, 12, R.color.muted, false));
        row.addView(info, ui.share(12));

        LinearLayout side = ui.column();
        side.addView(ui.text((revenue ? "+ " : expense ? "− " : "") + money(entry.amount), 15,
                revenue ? R.color.positive : expense ? R.color.negative : R.color.ink, true));
        if (entry.pending) {
            TextView status = ui.text(revenue ? "a receber" : "a pagar", 12, R.color.warning, true);
            status.setGravity(Gravity.END);
            side.addView(status);
        }
        LinearLayout.LayoutParams sideParams = new LinearLayout.LayoutParams(-2, -2);
        sideParams.leftMargin = ui.dp(8);
        row.addView(side, sideParams);
        row.setOnClickListener(v -> showEntry(entry));
        return row;
    }

    private void showEntry(EntryStore.Entry entry) {
        LinearLayout body = ui.column();
        body.setPadding(ui.dp(24), ui.dp(8), ui.dp(24), ui.dp(8));
        body.addView(ui.text(money(entry.amount), 26, R.color.ink, true));
        addDetail(body, "Tipo", entry.kind);
        addDetail(body, "Data", entry.date == null
                ? EntryDate.formatOrUnknown(entry.createdAt) : EntryDate.formatDay(entry.date));
        if (entry.createdAt > 0) addDetail(body, "Registrado em", EntryDate.format(entry.createdAt));
        addDetail(body, "Forma de pagamento", entry.payment);
        addDetail(body, "Detalhes", entry.details);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(entry.description).setView(scroll)
                .setPositiveButton("Fechar", null)
                .setNegativeButton("Excluir", (d, which) -> confirmDelete(entry.id, entry.description))
                .create();
        if (entry.pending) {
            addAction(body, EntryKind.isRevenue(entry.kind) ? "Marcar como recebido" : "Marcar como pago", v -> {
                store.settle(entry.id);
                dialog.dismiss();
                refreshAll();
            });
        }
        if (!entry.scannedPath.isEmpty()) {
            addAction(body, "Ver cópia digitalizada", v -> showSavedReceipt(entry.scannedPath, "Cópia digitalizada"));
        }
        if (!entry.originalPath.isEmpty()) {
            addAction(body, "Ver foto original", v -> showSavedReceipt(entry.originalPath, "Foto original"));
        }
        dialog.show();
    }

    private void addDetail(LinearLayout body, String label, String value) {
        if (value.isEmpty()) return;
        body.addView(ui.text(label, 12, R.color.muted, true), ui.below(12));
        body.addView(ui.text(value, 15, R.color.ink, false), ui.below(2));
    }

    private void addAction(LinearLayout body, String label, View.OnClickListener action) {
        Button button = ui.softButton(label);
        button.setOnClickListener(action);
        body.addView(button, ui.below(12));
    }

    private void confirmDelete(long id, String description) {
        new AlertDialog.Builder(this)
                .setTitle("Excluir lançamento?")
                .setMessage("\"" + description + "\" e o comprovante anexado serão removidos. Não dá para desfazer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (dialog, which) -> {
                    for (String path : store.delete(id)) deleteQuietly(new File(path));
                    refreshAll();
                    toast("Lançamento excluído.");
                })
                .show();
    }

    // ---------------------------------------------------------------- Exportação

    private void createCsvExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "DailyOffice-lancamentos.csv");
        try {
            startActivityForResult(intent, REQUEST_EXPORT_CSV);
        } catch (ActivityNotFoundException ex) {
            toast("Nenhum aplicativo disponível para salvar o arquivo.");
        }
    }

    private void writeCsvExport(Uri uri) {
        // "wt" trunca o arquivo; só com "w" sobraria o final de uma exportação maior sobrescrita.
        try (Cursor c = store.exportCursor();
             OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
            if (output == null) throw new IOException("Não foi possível abrir o destino.");
            OutputStreamWriter writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
            writer.write("\uFEFF");
            writer.write("ID;Data e hora;Categoria;Valor (R$);Descrição;Forma de pagamento;Detalhes da compra;"
                    + "Data do lançamento;Situação\r\n");
            while (c.moveToNext()) {
                String kind = c.getString(2);
                LocalDate date = EntryDate.effective(c.getString(7), c.getLong(1));
                String status = !EntryKind.canBePending(kind) ? ""
                        : c.getInt(8) == 0 ? (EntryKind.isRevenue(kind) ? "Recebido" : "Pago")
                        : EntryKind.isRevenue(kind) ? "A receber" : "A pagar";
                String[] fields = {String.valueOf(c.getLong(0)),
                        c.getLong(1) > 0 ? EntryDate.format(c.getLong(1)) : "",
                        kind, BrazilianMoney.formatCents(c.getLong(3)), c.getString(4), c.getString(5),
                        c.getString(6), date == null ? "" : EntryDate.formatDay(date), status};
                for (int i = 0; i < fields.length; i++) {
                    if (i > 0) writer.write(';');
                    writer.write(CsvUtils.escape(fields[i]));
                }
                writer.write("\r\n");
            }
            writer.flush();
            toast("Histórico exportado em CSV.");
        } catch (IOException | RuntimeException ex) {
            toast("Falha ao exportar. Verifique o local escolhido e tente novamente.");
        }
    }

    // ---------------------------------------------------------------- Apoio

    private static long safeAdd(long a, long b) {
        try { return Math.addExact(a, b); } catch (ArithmeticException e) { return Long.MAX_VALUE; }
    }

    private static String money(long cents) { return "R$ " + BrazilianMoney.formatCents(cents); }

    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    @Override protected void onDestroy() {
        if (textRecognizer != null) textRecognizer.close();
        recycleReceiptBitmaps();
        store.close();
        super.onDestroy();
    }
}
