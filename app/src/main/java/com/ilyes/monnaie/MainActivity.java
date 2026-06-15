package com.ilyes.monnaie;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String COLOR_BG = "#F4F7FB";
    private static final String COLOR_DARK = "#102A43";
    private static final String COLOR_BLUE = "#2F80ED";
    private static final String COLOR_TEXT = "#1F2933";
    private static final String COLOR_MUTED = "#627D98";
    private static final String COLOR_BORDER = "#D9E2EC";
    private static final String COLOR_GREEN = "#27AE60";
    private static final String COLOR_RED = "#E74C3C";
    private static final String KIND_TO_RETURN = "À rendre";
    private static final String KIND_FOR_ME = "À moi";
    private static final int REQUEST_CREATE_BACKUP = 7001;
    private static final int REQUEST_RESTORE_BACKUP = 7002;
    private static final String BACKUP_FORMAT = "monnaie-transactions-backup";
    private static final int BACKUP_VERSION = 1;
    private static final String PREF_NAME = "monnaie_prefs";
    private static final String KEY_LAST_BACKUP = "last_backup";

    private DatabaseHelper db;
    private final DecimalFormat moneyFormat = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.FRANCE));
    private final DecimalFormat rateFormat = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.FRANCE));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new DatabaseHelper(this);
        showPeopleScreen();
    }

    @Override
    public void onBackPressed() {
        Object tag = getWindow().getDecorView().getTag();
        if (tag instanceof String && (tag.equals("transactions") || tag.equals("stats") || tag.equals("backup"))) {
            showPeopleScreen();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();
        if (requestCode == REQUEST_CREATE_BACKUP) {
            writeBackupToUri(uri);
        } else if (requestCode == REQUEST_RESTORE_BACKUP) {
            loadBackupForConfirmation(uri);
        }
    }

    private void showPeopleScreen() {
        getWindow().getDecorView().setTag("people");

        LinearLayout root = baseRoot();
        root.addView(header("Transactions monnaie", "Gestion locale des personnes et des échanges", null));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        content.addView(tabBar("people"), new LinearLayout.LayoutParams(-1, dp(48)));
        addSpace(content, 14);

        Button addButton = primaryButton("+ Ajouter une personne");
        addButton.setOnClickListener(v -> showAddPersonDialog());
        content.addView(addButton, new LinearLayout.LayoutParams(-1, dp(52)));
        addSpace(content, 16);

        List<PersonSummary> people = db.getPeopleWithSummary();
        if (people.isEmpty()) {
            content.addView(emptyState(
                    "Aucune personne pour l'instant",
                    "Ajoute une personne, puis clique dessus pour enregistrer ses transactions en euros et dinars."
            ));
        } else {
            ScrollView scrollView = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            scrollView.addView(list);
            content.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));

            for (PersonSummary person : people) {
                list.addView(personCard(person));
                addSpace(list, 12);
            }
        }

        setContentView(root);
    }

    private void showBackupScreen() {
        getWindow().getDecorView().setTag("backup");

        LinearLayout root = baseRoot();
        root.addView(header("Sauvegarde", "Exporter ou restaurer toutes les données", v -> showPeopleScreen()));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        content.addView(tabBar("backup"), new LinearLayout.LayoutParams(-1, dp(48)));
        addSpace(content, 16);

        ScrollView scrollView = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(list);
        content.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));

        list.addView(backupCard());
        addSpace(list, 14);

        String lastBackupDate = getSharedPreferences(PREF_NAME, MODE_PRIVATE).getString(KEY_LAST_BACKUP, "Jamais");

        LinearLayout infoCard = cardContainer();
        infoCard.addView(label("Ce qui est sauvegardé", 18, COLOR_TEXT, Typeface.BOLD));
        TextView info = label(
                "Toutes les personnes, transactions, dates, montants, taux de change et catégories À rendre / À moi.",
                13,
                COLOR_MUTED,
                Typeface.NORMAL
        );
        info.setPadding(0, dp(7), 0, 0);
        infoCard.addView(info);
        addSpace(infoCard, 10);
        infoCard.addView(fieldLine("Format", "Fichier JSON"));
        infoCard.addView(fieldLine("Stockage conseillé", "Google Drive"));
        infoCard.addView(fieldLine("Restauration", "Remplace les données actuelles"));
        infoCard.addView(fieldLine("Dernière sauvegarde", lastBackupDate));
        list.addView(infoCard);

        setContentView(root);
    }

    private LinearLayout backupCard() {
        LinearLayout card = cardContainer();
        card.addView(label("Sauvegarde des données", 18, COLOR_TEXT, Typeface.BOLD));

        TextView description = label(
                "Enregistre un fichier JSON dans Google Drive ou restaure une sauvegarde existante.",
                13,
                COLOR_MUTED,
                Typeface.NORMAL
        );
        description.setPadding(0, dp(5), 0, 0);
        card.addView(description);
        addSpace(card, 12);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(actions);

        Button saveButton = secondaryButton("Sauvegarder");
        saveButton.setOnClickListener(v -> launchBackupFilePicker());
        actions.addView(saveButton, new LinearLayout.LayoutParams(0, dp(46), 1));
        addHorizontalSpace(actions, 8);

        Button restoreButton = secondaryButton("Restaurer");
        restoreButton.setOnClickListener(v -> launchRestoreFilePicker());
        actions.addView(restoreButton, new LinearLayout.LayoutParams(0, dp(46), 1));

        TextView note = label(
                "La sauvegarde automatique Android est aussi activée pour les réinstallations et changements de téléphone.",
                11,
                COLOR_MUTED,
                Typeface.NORMAL
        );
        note.setPadding(0, dp(10), 0, 0);
        card.addView(note);
        return card;
    }

    private void launchBackupFilePicker() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "Transactions_" +
                new SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.FRANCE).format(new Date()) + ".json");
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_CREATE_BACKUP);
    }

    private void launchRestoreFilePicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_RESTORE_BACKUP);
    }

    private void writeBackupToUri(Uri uri) {
        try {
            String json = db.exportBackupJson();
            try (OutputStream output = getContentResolver().openOutputStream(uri, "w")) {
                if (output == null) {
                    throw new IllegalStateException("Impossible d'ouvrir le fichier sélectionné.");
                }
                try (BufferedWriter writer = new BufferedWriter(
                        new OutputStreamWriter(output, StandardCharsets.UTF_8))) {
                    writer.write(json);
                    writer.flush();
                }
            }
            String date = now();
            getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit().putString(KEY_LAST_BACKUP, date).apply();
            Toast.makeText(this, "Sauvegarde enregistrée avec succès.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            showErrorDialog("Échec de la sauvegarde", e.getMessage());
        }
    }

    private void loadBackupForConfirmation(Uri uri) {
        try {
            String json = readTextFromUri(uri);
            BackupPreview preview = db.inspectBackup(json);

            new AlertDialog.Builder(this)
                    .setTitle("Restaurer cette sauvegarde ?")
                    .setMessage(
                            preview.peopleCount + " personne(s) et " + preview.transactionCount +
                                    " transaction(s) seront restaurées.\n\n" +
                                    "Attention : les données actuellement présentes dans l'application seront remplacées."
                    )
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Restaurer", (dialog, which) -> restoreBackup(json))
                    .show();
        } catch (Exception e) {
            showErrorDialog("Fichier de sauvegarde invalide", e.getMessage());
        }
    }

    private String readTextFromUri(Uri uri) throws Exception {
        StringBuilder builder = new StringBuilder();
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IllegalStateException("Impossible d'ouvrir le fichier sélectionné.");
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line).append('\n');
                }
            }
        }
        if (builder.length() == 0) {
            throw new IllegalArgumentException("Le fichier est vide.");
        }
        return builder.toString();
    }

    private void restoreBackup(String json) {
        try {
            db.restoreBackupJson(json);
            Toast.makeText(this, "Données restaurées avec succès.", Toast.LENGTH_LONG).show();
            showPeopleScreen();
        } catch (Exception e) {
            showErrorDialog("Échec de la restauration", e.getMessage());
        }
    }

    private void showErrorDialog(String title, String message) {
        String safeMessage = message == null || message.trim().isEmpty()
                ? "Une erreur inconnue s'est produite."
                : message;
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(safeMessage)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showStatisticsScreen() {
        getWindow().getDecorView().setTag("stats");

        LinearLayout root = baseRoot();
        root.addView(header("Statistiques", "Totaux des transactions par type", v -> showPeopleScreen()));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        content.addView(tabBar("stats"), new LinearLayout.LayoutParams(-1, dp(48)));
        addSpace(content, 16);

        StatsSummary stats = db.getGlobalStats();

        ScrollView scrollView = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(list);
        content.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));

        list.addView(statSectionCard(
                "À rendre",
                "Somme totale des transactions que tu dois rendre.",
                stats.countToReturn,
                stats.totalToReturnEur,
                stats.totalToReturnDzd,
                COLOR_RED
        ));
        addSpace(list, 14);

        list.addView(statSectionCard(
                "À moi",
                "Somme totale des transactions qui sont pour toi.",
                stats.countForMe,
                stats.totalForMeEur,
                stats.totalForMeDzd,
                COLOR_GREEN
        ));
        addSpace(list, 14);

        LinearLayout balance = cardContainer();
        balance.addView(label("Solde net", 20, COLOR_TEXT, Typeface.BOLD));
        balance.addView(label("Calculé comme : À moi − À rendre", 13, COLOR_MUTED, Typeface.NORMAL));
        addSpace(balance, 12);
        balance.addView(fieldLine("Solde en euros", formatMoney(stats.totalForMeEur - stats.totalToReturnEur) + " €"));
        balance.addView(fieldLine("Solde en dinars", formatMoney(stats.totalForMeDzd - stats.totalToReturnDzd) + " DA"));
        list.addView(balance);

        setContentView(root);
    }

    private LinearLayout statSectionCard(String title, String subtitle, int count, double totalEur, double totalDzd, String accentColor) {
        LinearLayout card = cardContainer();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        top.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        texts.addView(label(title, 21, COLOR_TEXT, Typeface.BOLD));
        texts.addView(label(subtitle, 13, COLOR_MUTED, Typeface.NORMAL));

        top.addView(smallPill(count + " ligne(s)", accentColor), new LinearLayout.LayoutParams(dp(116), dp(38)));

        addSpace(card, 14);
        card.addView(fieldLine("Total en euros", formatMoney(totalEur) + " €"));
        card.addView(fieldLine("Total en dinars", formatMoney(totalDzd) + " DA"));
        TextView note = label("Le total en dinars additionne seulement les transactions qui ont un taux de change.", 12, COLOR_MUTED, Typeface.NORMAL);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);

        return card;
    }

    private void showTransactionsScreen(long personId, String personName) {
        getWindow().getDecorView().setTag("transactions");

        LinearLayout root = baseRoot();
        root.addView(header(personName, "Transactions enregistrées", v -> showPeopleScreen()));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(24));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        PersonSummary summary = db.getSummaryForPerson(personId, personName);
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(stats, new LinearLayout.LayoutParams(-1, dp(92)));
        stats.addView(statBox("Total €", formatMoney(summary.totalEur) + " €"), new LinearLayout.LayoutParams(0, -1, 1));
        addHorizontalSpace(stats, 10);
        stats.addView(statBox("Total DZD", formatMoney(summary.totalDzd) + " DA"), new LinearLayout.LayoutParams(0, -1, 1));

        addSpace(content, 14);

        Button addButton = primaryButton("+ Ajouter une transaction");
        addButton.setOnClickListener(v -> showAddTransactionDialog(personId, personName));
        content.addView(addButton, new LinearLayout.LayoutParams(-1, dp(52)));
        addSpace(content, 14);

        List<TransactionRecord> transactions = db.getTransactions(personId);
        if (transactions.isEmpty()) {
            content.addView(emptyState(
                    "Aucune transaction",
                    "Ajoute une ligne avec le montant en euros. Le taux de change est optionnel : si tu le laisses vide, il n'y aura pas d'équivalent en dinars."
            ));
        } else {
            content.addView(transactionListCard(personId, personName, transactions), new LinearLayout.LayoutParams(-1, 0, 1));
        }

        setContentView(root);
    }

    private LinearLayout transactionListCard(long personId, String personName, List<TransactionRecord> transactions) {
        LinearLayout card = cardContainer();
        card.setPadding(dp(12), dp(12), dp(12), dp(12));

        TextView note = label("Chaque transaction est affichée sous forme de fiche. Le taux et l'équivalent en dinars peuvent être vides.", 13, COLOR_MUTED, Typeface.NORMAL);
        note.setPadding(dp(2), dp(0), dp(2), dp(10));
        card.addView(note);

        ScrollView scrollView = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(list);

        for (TransactionRecord tr : transactions) {
            list.addView(transactionCard(personId, personName, tr));
            addSpace(list, 12);
        }

        card.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        return card;
    }

    private LinearLayout transactionCard(long personId, String personName, TransactionRecord tr) {
        LinearLayout item = cardContainer();
        item.setPadding(dp(14), dp(14), dp(14), dp(14));
        item.setOnClickListener(v -> showEditTransactionDialog(personId, personName, tr));
        item.setOnLongClickListener(v -> {
            confirmDeleteTransaction(personId, personName, tr.id);
            return true;
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        item.addView(top);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        top.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        titles.addView(label("Transaction", 17, COLOR_TEXT, Typeface.BOLD));
        titles.addView(label(tr.createdAt, 12, COLOR_MUTED, Typeface.NORMAL));

        String kindColor = KIND_FOR_ME.equals(tr.kind) ? COLOR_GREEN : COLOR_RED;
        top.addView(smallPill(tr.kind, kindColor), new LinearLayout.LayoutParams(dp(106), dp(36)));

        addSpace(item, 12);
        item.addView(fieldLine("Montant en euro", formatMoney(tr.amountEur) + " €"));
        item.addView(fieldLine("Équivalent en dinars", tr.amountDzd == null ? "—" : formatMoney(tr.amountDzd) + " DA"));
        item.addView(fieldLine("Taux de change", tr.rate == null ? "—" : formatRate(tr.rate) + " DA / €"));
        item.addView(fieldLine("Type", tr.kind));
        item.addView(fieldLine("Date d'ajout", tr.createdAt));

        addSpace(item, 12);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        item.addView(actions);

        Button editButton = secondaryButton("Modifier");
        editButton.setOnClickListener(v -> showEditTransactionDialog(personId, personName, tr));
        actions.addView(editButton, new LinearLayout.LayoutParams(0, dp(44), 1));
        addHorizontalSpace(actions, 8);

        Button deleteButton = dangerButton("Supprimer");
        deleteButton.setOnClickListener(v -> confirmDeleteTransaction(personId, personName, tr.id));
        actions.addView(deleteButton, new LinearLayout.LayoutParams(0, dp(44), 1));

        return item;
    }

    private LinearLayout fieldLine(String title, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));

        TextView left = label(title, 13, COLOR_MUTED, Typeface.BOLD);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        TextView right = label(value, 14, COLOR_TEXT, Typeface.BOLD);
        right.setGravity(Gravity.END);
        row.addView(right, new LinearLayout.LayoutParams(0, -2, 1));

        return row;
    }

    private LinearLayout tabBar(String selectedTab) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.HORIZONTAL);
        wrapper.setPadding(dp(4), dp(4), dp(4), dp(4));
        wrapper.setBackground(roundDrawable("#FFFFFF", 16, 1, COLOR_BORDER));

        Button peopleButton = "people".equals(selectedTab) ? primaryButton("Personnes") : secondaryButton("Personnes");
        peopleButton.setTextSize(12);
        peopleButton.setOnClickListener(v -> showPeopleScreen());
        wrapper.addView(peopleButton, new LinearLayout.LayoutParams(0, -1, 1));
        addHorizontalSpace(wrapper, 6);

        Button statsButton = "stats".equals(selectedTab) ? primaryButton("Statistiques") : secondaryButton("Statistiques");
        statsButton.setTextSize(12);
        statsButton.setOnClickListener(v -> showStatisticsScreen());
        wrapper.addView(statsButton, new LinearLayout.LayoutParams(0, -1, 1));
        addHorizontalSpace(wrapper, 6);

        Button backupButton = "backup".equals(selectedTab) ? primaryButton("Sauvegarde") : secondaryButton("Sauvegarde");
        backupButton.setTextSize(12);
        backupButton.setOnClickListener(v -> showBackupScreen());
        wrapper.addView(backupButton, new LinearLayout.LayoutParams(0, -1, 1));

        return wrapper;
    }

    private LinearLayout personCard(PersonSummary person) {
        LinearLayout card = cardContainer();
        card.setOnClickListener(v -> showTransactionsScreen(person.id, person.name));
        card.setOnLongClickListener(v -> {
            confirmDeletePerson(person.id, person.name);
            return true;
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top, new LinearLayout.LayoutParams(-1, -2));

        TextView avatar = new TextView(this);
        avatar.setText(person.name.substring(0, 1).toUpperCase(Locale.FRANCE));
        avatar.setTextSize(22);
        avatar.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        avatar.setTextColor(Color.WHITE);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(roundDrawable(COLOR_BLUE, 18, 0, null));
        top.addView(avatar, new LinearLayout.LayoutParams(dp(54), dp(54)));
        addHorizontalSpace(top, 12);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        top.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        texts.addView(label(person.name, 19, COLOR_TEXT, Typeface.BOLD));
        texts.addView(label(person.transactionCount + " transaction(s)", 13, COLOR_MUTED, Typeface.NORMAL));

        TextView arrow = label("›", 32, COLOR_MUTED, Typeface.BOLD);
        arrow.setGravity(Gravity.CENTER);
        top.addView(arrow, new LinearLayout.LayoutParams(dp(32), dp(54)));

        addSpace(card, 14);

        LinearLayout totals = new LinearLayout(this);
        totals.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(totals);
        totals.addView(smallPill("€ " + formatMoney(person.totalEur), COLOR_GREEN), new LinearLayout.LayoutParams(0, dp(38), 1));
        addHorizontalSpace(totals, 8);
        totals.addView(smallPill("DA " + formatMoney(person.totalDzd), COLOR_BLUE), new LinearLayout.LayoutParams(0, dp(38), 1));

        TextView hint = label("Clique sur la carte pour ouvrir les transactions", 12, COLOR_MUTED, Typeface.NORMAL);
        hint.setPadding(0, dp(10), 0, 0);
        card.addView(hint);

        addSpace(card, 10);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(actions);

        Button editButton = secondaryButton("Modifier nom");
        editButton.setOnClickListener(v -> showEditPersonDialog(person.id, person.name));
        actions.addView(editButton, new LinearLayout.LayoutParams(0, dp(42), 1));
        addHorizontalSpace(actions, 8);

        Button deleteButton = dangerButton("Supprimer");
        deleteButton.setOnClickListener(v -> confirmDeletePerson(person.id, person.name));
        actions.addView(deleteButton, new LinearLayout.LayoutParams(0, dp(42), 1));

        return card;
    }

    private void showAddPersonDialog() {
        final EditText input = new EditText(this);
        input.setHint("Nom de la personne");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Ajouter une personne")
                .setView(wrapDialogView(input))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Ajouter", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) {
                    input.setError("Nom obligatoire");
                    return;
                }
                db.addPerson(name);
                dialog.dismiss();
                showPeopleScreen();
            });
            input.requestFocus();
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        dialog.show();
    }

    private void showEditPersonDialog(long personId, String currentName) {
        final EditText input = new EditText(this);
        input.setHint("Nom de la personne");
        input.setSingleLine(true);
        input.setText(currentName);
        input.setSelection(input.getText().length());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Modifier la personne")
                .setView(wrapDialogView(input))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Enregistrer", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) {
                    input.setError("Nom obligatoire");
                    return;
                }
                db.updatePerson(personId, name);
                dialog.dismiss();
                showPeopleScreen();
            });
            input.requestFocus();
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        dialog.show();
    }

    private void showAddTransactionDialog(long personId, String personName) {
        showTransactionDialog(personId, personName, null);
    }

    private void showEditTransactionDialog(long personId, String personName, TransactionRecord transaction) {
        showTransactionDialog(personId, personName, transaction);
    }

    private void showTransactionDialog(long personId, String personName, TransactionRecord transaction) {
        boolean isEdit = transaction != null;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), dp(0));

        EditText amountInput = input("Montant en euro, ex: 100");
        EditText rateInput = input("Taux DZD pour 1 €, optionnel");
        if (isEdit) {
            amountInput.setText(formatInput(transaction.amountEur));
            if (transaction.rate != null) {
                rateInput.setText(formatInput(transaction.rate));
            }
        }

        form.addView(amountInput);
        addSpace(form, 10);
        form.addView(rateInput);
        addSpace(form, 14);

        TextView typeLabel = label("Type de transaction", 13, COLOR_MUTED, Typeface.BOLD);
        form.addView(typeLabel);
        addSpace(form, 6);

        RadioGroup kindGroup = new RadioGroup(this);
        kindGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton toReturn = new RadioButton(this);
        toReturn.setText(KIND_TO_RETURN);
        toReturn.setTextColor(Color.parseColor(COLOR_TEXT));
        toReturn.setId(View.generateViewId());
        RadioButton forMe = new RadioButton(this);
        forMe.setText(KIND_FOR_ME);
        forMe.setTextColor(Color.parseColor(COLOR_TEXT));
        forMe.setId(View.generateViewId());
        RadioGroup.LayoutParams toReturnParams = new RadioGroup.LayoutParams(0, -2);
        toReturnParams.weight = 1f;
        kindGroup.addView(toReturn, toReturnParams);
        RadioGroup.LayoutParams forMeParams = new RadioGroup.LayoutParams(0, -2);
        forMeParams.weight = 1f;
        kindGroup.addView(forMe, forMeParams);
        if (isEdit && KIND_FOR_ME.equals(transaction.kind)) {
            kindGroup.check(forMe.getId());
        } else {
            kindGroup.check(toReturn.getId());
        }
        form.addView(kindGroup);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "Modifier la transaction" : "Nouvelle transaction")
                .setMessage("Le taux de change est optionnel. Si tu le laisses vide, aucun équivalent en dinars ne sera enregistré.")
                .setView(form)
                .setNegativeButton("Annuler", null)
                .setPositiveButton(isEdit ? "Enregistrer" : "Ajouter", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Double amount = parseNumber(amountInput.getText().toString());
                Double rate = parseNumber(rateInput.getText().toString());

                if (amount == null || amount <= 0) {
                    amountInput.setError("Montant invalide");
                    return;
                }
                if (rate != null && rate <= 0) {
                    rateInput.setError("Taux invalide");
                    return;
                }

                String kind = kindGroup.getCheckedRadioButtonId() == forMe.getId() ? KIND_FOR_ME : KIND_TO_RETURN;
                Double dzd = rate == null ? null : amount * rate;
                if (isEdit) {
                    db.updateTransaction(transaction.id, amount, dzd, rate, kind);
                } else {
                    db.addTransaction(personId, amount, dzd, rate, kind);
                }
                dialog.dismiss();
                showTransactionsScreen(personId, personName);
            });
            amountInput.requestFocus();
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });
        dialog.show();
    }

    private EditText input(String hint) {
        EditText editText = new EditText(this);
        editText.setHint(hint);
        editText.setSingleLine(true);
        editText.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        editText.setPadding(dp(14), dp(10), dp(14), dp(10));
        return editText;
    }

    private Double parseNumber(String raw) {
        try {
            String normalized = raw.trim().replace(" ", "").replace(",", ".");
            if (normalized.isEmpty()) return null;
            return Double.parseDouble(normalized);
        } catch (Exception e) {
            return null;
        }
    }

    private void confirmDeleteTransaction(long personId, String personName, long transactionId) {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer la transaction ?")
                .setMessage("Cette ligne sera supprimée définitivement.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (dialog, which) -> {
                    db.deleteTransaction(transactionId);
                    showTransactionsScreen(personId, personName);
                })
                .show();
    }

    private void confirmDeletePerson(long personId, String personName) {
        new AlertDialog.Builder(this)
                .setTitle("Supprimer " + personName + " ?")
                .setMessage("Toutes les transactions de cette personne seront aussi supprimées.")
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (dialog, which) -> {
                    db.deletePerson(personId);
                    showPeopleScreen();
                })
                .show();
    }

    private LinearLayout baseRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor(COLOR_BG));
        return root;
    }

    private LinearLayout header(String title, String subtitle, View.OnClickListener backAction) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(18), dp(26), dp(18), dp(18));
        header.setBackground(roundDrawable(COLOR_DARK, 0, 0, null));

        if (backAction != null) {
            TextView back = label("‹ Retour", 15, "#FFFFFF", Typeface.BOLD);
            back.setPadding(0, 0, 0, dp(10));
            back.setOnClickListener(backAction);
            header.addView(back);
        }

        TextView titleView = label(title, 26, "#FFFFFF", Typeface.BOLD);
        titleView.setLetterSpacing(0.01f);
        header.addView(titleView);

        TextView subtitleView = label(subtitle, 14, "#D9E2EC", Typeface.NORMAL);
        subtitleView.setPadding(0, dp(6), 0, 0);
        header.addView(subtitleView);

        return header;
    }

    private LinearLayout cardContainer() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(roundDrawable("#FFFFFF", 18, 1, COLOR_BORDER));
        card.setElevation(dp(2));
        return card;
    }

    private Button primaryButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.WHITE);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setBackground(roundDrawable(COLOR_BLUE, 16, 0, null));
        return button;
    }

    private Button secondaryButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.parseColor(COLOR_BLUE));
        button.setTextSize(13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setBackground(roundDrawable("#EAF2FF", 14, 1, "#BBD7FF"));
        return button;
    }

    private Button dangerButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.parseColor(COLOR_RED));
        button.setTextSize(13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setBackground(roundDrawable("#FFF0F0", 14, 1, "#F5B7B1"));
        return button;
    }

    private LinearLayout emptyState(String title, String subtitle) {
        LinearLayout box = cardContainer();
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(24), dp(42), dp(24), dp(42));
        TextView icon = label("☁", 42, COLOR_BLUE, Typeface.BOLD);
        icon.setGravity(Gravity.CENTER);
        box.addView(icon);
        TextView titleView = label(title, 19, COLOR_TEXT, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        box.addView(titleView);
        TextView subtitleView = label(subtitle, 14, COLOR_MUTED, Typeface.NORMAL);
        subtitleView.setGravity(Gravity.CENTER);
        subtitleView.setPadding(0, dp(8), 0, 0);
        box.addView(subtitleView);
        return box;
    }

    private LinearLayout statBox(String title, String value) {
        LinearLayout wrapper = cardContainer();
        wrapper.setPadding(dp(14), dp(12), dp(14), dp(12));
        wrapper.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = label(title, 12, COLOR_MUTED, Typeface.BOLD);
        TextView valueView = label(value, 17, COLOR_TEXT, Typeface.BOLD);
        valueView.setPadding(0, dp(7), 0, 0);
        wrapper.addView(titleView);
        wrapper.addView(valueView);
        return wrapper;
    }

    private TextView smallPill(String text, String color) {
        TextView pill = label(text, 13, color, Typeface.BOLD);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(roundDrawable("#F4F7FB", 14, 1, COLOR_BORDER));
        return pill;
    }

    private TextView label(String text, int sp, String color, int style) {
        TextView textView = new TextView(this);
        textView.setText(text);
        textView.setTextSize(sp);
        textView.setTextColor(Color.parseColor(color));
        textView.setTypeface(Typeface.DEFAULT, style);
        textView.setIncludeFontPadding(true);
        return textView;
    }

    private GradientDrawable roundDrawable(String color, int radiusDp, int strokeDp, String strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Color.parseColor(color));
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0 && strokeColor != null) {
            drawable.setStroke(dp(strokeDp), Color.parseColor(strokeColor));
        }
        return drawable;
    }

    private LinearLayout wrapDialogView(View view) {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setPadding(dp(20), dp(8), dp(20), dp(0));
        wrapper.addView(view, new LinearLayout.LayoutParams(-1, -2));
        return wrapper;
    }

    private void addSpace(LinearLayout parent, int heightDp) {
        View space = new View(this);
        parent.addView(space, new LinearLayout.LayoutParams(1, dp(heightDp)));
    }

    private void addHorizontalSpace(LinearLayout parent, int widthDp) {
        View space = new View(this);
        parent.addView(space, new LinearLayout.LayoutParams(dp(widthDp), 1));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String now() {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(new Date());
    }

    private String formatMoney(double value) {
        return moneyFormat.format(value);
    }

    private String formatRate(double value) {
        return rateFormat.format(value);
    }

    private String formatInput(double value) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.FRANCE)).format(value);
    }

    private static class BackupPreview {
        int peopleCount;
        int transactionCount;
    }

    private static class PersonSummary {
        long id;
        String name;
        int transactionCount;
        double totalEur;
        double totalDzd;
    }

    private static class StatsSummary {
        int countToReturn;
        int countForMe;
        double totalToReturnEur;
        double totalToReturnDzd;
        double totalForMeEur;
        double totalForMeDzd;
    }

    private static class TransactionRecord {
        long id;
        double amountEur;
        Double amountDzd;
        Double rate;
        String kind;
        String createdAt;
    }


    private class DatabaseHelper extends SQLiteOpenHelper {
        private static final String DB_NAME = "monnaie_transactions.db";
        private static final int DB_VERSION = 3;

        DatabaseHelper(Context context) {
            super(context, DB_NAME, null, DB_VERSION);
        }

        @Override
        public void onConfigure(SQLiteDatabase db) {
            super.onConfigure(db);
            db.setForeignKeyConstraintsEnabled(true);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE people (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "name TEXT NOT NULL," +
                    "created_at TEXT NOT NULL" +
                    ")");
            db.execSQL("CREATE TABLE transactions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "person_id INTEGER NOT NULL," +
                    "amount_eur REAL NOT NULL," +
                    "amount_dzd REAL," +
                    "rate REAL," +
                    "kind TEXT NOT NULL DEFAULT 'À rendre'," +
                    "created_at TEXT NOT NULL," +
                    "FOREIGN KEY(person_id) REFERENCES people(id) ON DELETE CASCADE" +
                    ")");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN kind TEXT NOT NULL DEFAULT 'À rendre'");
            }
            if (oldVersion < 3) {
                db.beginTransaction();
                try {
                    db.execSQL("CREATE TABLE transactions_new (" +
                            "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "person_id INTEGER NOT NULL," +
                            "amount_eur REAL NOT NULL," +
                            "amount_dzd REAL," +
                            "rate REAL," +
                            "kind TEXT NOT NULL DEFAULT 'À rendre'," +
                            "created_at TEXT NOT NULL," +
                            "FOREIGN KEY(person_id) REFERENCES people(id) ON DELETE CASCADE" +
                            ")");
                    db.execSQL("INSERT INTO transactions_new (id, person_id, amount_eur, amount_dzd, rate, kind, created_at) " +
                            "SELECT id, person_id, amount_eur, amount_dzd, rate, kind, created_at FROM transactions");
                    db.execSQL("DROP TABLE transactions");
                    db.execSQL("ALTER TABLE transactions_new RENAME TO transactions");
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            }
        }

        String exportBackupJson() throws JSONException {
            JSONObject root = new JSONObject();
            root.put("format", BACKUP_FORMAT);
            root.put("version", BACKUP_VERSION);
            root.put("exportedAt", new SimpleDateFormat(
                    "yyyy-MM-dd'T'HH:mm:ssZ",
                    Locale.FRANCE
            ).format(new Date()));

            JSONArray peopleArray = new JSONArray();
            SQLiteDatabase database = getReadableDatabase();
            try (Cursor cursor = database.rawQuery(
                    "SELECT id, name, created_at FROM people ORDER BY id ASC",
                    null)) {
                while (cursor.moveToNext()) {
                    JSONObject person = new JSONObject();
                    person.put("id", cursor.getLong(0));
                    person.put("name", cursor.getString(1));
                    person.put("createdAt", cursor.getString(2));
                    peopleArray.put(person);
                }
            }

            JSONArray transactionArray = new JSONArray();
            try (Cursor cursor = database.rawQuery(
                    "SELECT id, person_id, amount_eur, amount_dzd, rate, kind, created_at " +
                            "FROM transactions ORDER BY id ASC",
                    null)) {
                while (cursor.moveToNext()) {
                    JSONObject transaction = new JSONObject();
                    transaction.put("id", cursor.getLong(0));
                    transaction.put("personId", cursor.getLong(1));
                    transaction.put("amountEur", cursor.getDouble(2));
                    transaction.put("amountDzd", cursor.isNull(3) ? JSONObject.NULL : cursor.getDouble(3));
                    transaction.put("rate", cursor.isNull(4) ? JSONObject.NULL : cursor.getDouble(4));
                    transaction.put("kind", cursor.isNull(5) ? KIND_TO_RETURN : cursor.getString(5));
                    transaction.put("createdAt", cursor.getString(6));
                    transactionArray.put(transaction);
                }
            }

            root.put("people", peopleArray);
            root.put("transactions", transactionArray);
            return root.toString(2);
        }

        BackupPreview inspectBackup(String json) throws JSONException {
            JSONObject root = new JSONObject(json);
            if (!BACKUP_FORMAT.equals(root.optString("format"))) {
                throw new JSONException("Ce fichier n'est pas une sauvegarde de l'application.");
            }
            if (root.optInt("version", -1) != BACKUP_VERSION) {
                throw new JSONException("Version de sauvegarde non prise en charge.");
            }

            JSONArray peopleArray = root.getJSONArray("people");
            JSONArray transactionArray = root.getJSONArray("transactions");
            Set<Long> personIds = new HashSet<>();
            Set<Long> transactionIds = new HashSet<>();

            for (int i = 0; i < peopleArray.length(); i++) {
                JSONObject person = peopleArray.getJSONObject(i);
                long id = person.getLong("id");
                String name = person.getString("name").trim();
                String createdAt = person.getString("createdAt").trim();
                if (id <= 0 || name.isEmpty() || createdAt.isEmpty() || !personIds.add(id)) {
                    throw new JSONException("Une personne de la sauvegarde est invalide.");
                }
            }

            for (int i = 0; i < transactionArray.length(); i++) {
                JSONObject transaction = transactionArray.getJSONObject(i);
                long id = transaction.getLong("id");
                long personId = transaction.getLong("personId");
                double amountEur = transaction.getDouble("amountEur");
                Double amountDzd = transaction.isNull("amountDzd")
                        ? null : transaction.getDouble("amountDzd");
                Double rate = transaction.isNull("rate")
                        ? null : transaction.getDouble("rate");
                String kind = transaction.getString("kind");
                String createdAt = transaction.getString("createdAt").trim();

                if (id <= 0 || !transactionIds.add(id) || !personIds.contains(personId)) {
                    throw new JSONException("Une transaction référence une personne inconnue.");
                }
                if (!isFiniteNumber(amountEur) || amountEur <= 0 ||
                        (amountDzd != null && (!isFiniteNumber(amountDzd) || amountDzd < 0)) ||
                        (rate != null && (!isFiniteNumber(rate) || rate <= 0))) {
                    throw new JSONException("Un montant ou un taux de la sauvegarde est invalide.");
                }
                if (!KIND_TO_RETURN.equals(kind) && !KIND_FOR_ME.equals(kind)) {
                    throw new JSONException("Un type de transaction est invalide.");
                }
                if (createdAt.isEmpty()) {
                    throw new JSONException("La date d'une transaction est invalide.");
                }
            }

            BackupPreview preview = new BackupPreview();
            preview.peopleCount = peopleArray.length();
            preview.transactionCount = transactionArray.length();
            return preview;
        }

        private boolean isFiniteNumber(double value) {
            return !Double.isNaN(value) && !Double.isInfinite(value);
        }

        void restoreBackupJson(String json) throws JSONException {
            inspectBackup(json);
            JSONObject root = new JSONObject(json);
            JSONArray peopleArray = root.getJSONArray("people");
            JSONArray transactionArray = root.getJSONArray("transactions");
            SQLiteDatabase database = getWritableDatabase();

            database.beginTransaction();
            try {
                database.delete("transactions", null, null);
                database.delete("people", null, null);
                database.execSQL("DELETE FROM sqlite_sequence WHERE name IN ('people', 'transactions')");

                for (int i = 0; i < peopleArray.length(); i++) {
                    JSONObject person = peopleArray.getJSONObject(i);
                    ContentValues values = new ContentValues();
                    values.put("id", person.getLong("id"));
                    values.put("name", person.getString("name").trim());
                    values.put("created_at", person.getString("createdAt"));
                    database.insertOrThrow("people", null, values);
                }

                for (int i = 0; i < transactionArray.length(); i++) {
                    JSONObject transaction = transactionArray.getJSONObject(i);
                    ContentValues values = new ContentValues();
                    values.put("id", transaction.getLong("id"));
                    values.put("person_id", transaction.getLong("personId"));
                    values.put("amount_eur", transaction.getDouble("amountEur"));
                    if (transaction.isNull("amountDzd")) {
                        values.putNull("amount_dzd");
                    } else {
                        values.put("amount_dzd", transaction.getDouble("amountDzd"));
                    }
                    if (transaction.isNull("rate")) {
                        values.putNull("rate");
                    } else {
                        values.put("rate", transaction.getDouble("rate"));
                    }
                    values.put("kind", transaction.getString("kind"));
                    values.put("created_at", transaction.getString("createdAt"));
                    database.insertOrThrow("transactions", null, values);
                }

                database.setTransactionSuccessful();
            } finally {
                database.endTransaction();
            }
        }

        long addPerson(String name) {
            ContentValues values = new ContentValues();
            values.put("name", name);
            values.put("created_at", now());
            return getWritableDatabase().insert("people", null, values);
        }

        void updatePerson(long personId, String name) {
            ContentValues values = new ContentValues();
            values.put("name", name);
            getWritableDatabase().update("people", values, "id = ?", new String[]{String.valueOf(personId)});
        }

        void deletePerson(long personId) {
            getWritableDatabase().delete("people", "id = ?", new String[]{String.valueOf(personId)});
        }

        void addTransaction(long personId, double amountEur, Double amountDzd, Double rate, String kind) {
            ContentValues values = new ContentValues();
            values.put("person_id", personId);
            values.put("amount_eur", amountEur);
            if (amountDzd == null) values.putNull("amount_dzd"); else values.put("amount_dzd", amountDzd);
            if (rate == null) values.putNull("rate"); else values.put("rate", rate);
            values.put("kind", kind);
            values.put("created_at", now());
            getWritableDatabase().insert("transactions", null, values);
        }

        void updateTransaction(long transactionId, double amountEur, Double amountDzd, Double rate, String kind) {
            ContentValues values = new ContentValues();
            values.put("amount_eur", amountEur);
            if (amountDzd == null) values.putNull("amount_dzd"); else values.put("amount_dzd", amountDzd);
            if (rate == null) values.putNull("rate"); else values.put("rate", rate);
            values.put("kind", kind);
            getWritableDatabase().update("transactions", values, "id = ?", new String[]{String.valueOf(transactionId)});
        }

        void deleteTransaction(long transactionId) {
            getWritableDatabase().delete("transactions", "id = ?", new String[]{String.valueOf(transactionId)});
        }

        PersonSummary getSummaryForPerson(long personId, String fallbackName) {
            PersonSummary summary = new PersonSummary();
            summary.id = personId;
            summary.name = fallbackName;
            SQLiteDatabase database = getReadableDatabase();
            try (Cursor cursor = database.rawQuery(
                    "SELECT p.name, COUNT(t.id), COALESCE(SUM(t.amount_eur), 0), COALESCE(SUM(t.amount_dzd), 0) " +
                            "FROM people p LEFT JOIN transactions t ON p.id = t.person_id WHERE p.id = ? GROUP BY p.id, p.name",
                    new String[]{String.valueOf(personId)})) {
                if (cursor.moveToFirst()) {
                    summary.name = cursor.getString(0);
                    summary.transactionCount = cursor.getInt(1);
                    summary.totalEur = cursor.getDouble(2);
                    summary.totalDzd = cursor.getDouble(3);
                }
            }
            return summary;
        }

        List<PersonSummary> getPeopleWithSummary() {
            List<PersonSummary> result = new ArrayList<>();
            SQLiteDatabase database = getReadableDatabase();
            try (Cursor cursor = database.rawQuery(
                    "SELECT p.id, p.name, COUNT(t.id), COALESCE(SUM(t.amount_eur), 0), COALESCE(SUM(t.amount_dzd), 0) " +
                            "FROM people p LEFT JOIN transactions t ON p.id = t.person_id " +
                            "GROUP BY p.id, p.name ORDER BY p.name COLLATE NOCASE ASC",
                    null)) {
                while (cursor.moveToNext()) {
                    PersonSummary person = new PersonSummary();
                    person.id = cursor.getLong(0);
                    person.name = cursor.getString(1);
                    person.transactionCount = cursor.getInt(2);
                    person.totalEur = cursor.getDouble(3);
                    person.totalDzd = cursor.getDouble(4);
                    result.add(person);
                }
            }
            return result;
        }

        StatsSummary getGlobalStats() {
            StatsSummary summary = new StatsSummary();
            SQLiteDatabase database = getReadableDatabase();
            try (Cursor cursor = database.rawQuery(
                    "SELECT kind, COUNT(id), COALESCE(SUM(amount_eur), 0), COALESCE(SUM(amount_dzd), 0) " +
                            "FROM transactions GROUP BY kind",
                    null)) {
                while (cursor.moveToNext()) {
                    String kind = cursor.isNull(0) ? KIND_TO_RETURN : cursor.getString(0);
                    int count = cursor.getInt(1);
                    double eur = cursor.getDouble(2);
                    double dzd = cursor.getDouble(3);
                    if (KIND_FOR_ME.equals(kind)) {
                        summary.countForMe = count;
                        summary.totalForMeEur = eur;
                        summary.totalForMeDzd = dzd;
                    } else {
                        summary.countToReturn += count;
                        summary.totalToReturnEur += eur;
                        summary.totalToReturnDzd += dzd;
                    }
                }
            }
            return summary;
        }

        List<TransactionRecord> getTransactions(long personId) {
            List<TransactionRecord> result = new ArrayList<>();
            SQLiteDatabase database = getReadableDatabase();
            try (Cursor cursor = database.rawQuery(
                    "SELECT id, amount_eur, amount_dzd, rate, created_at, kind FROM transactions WHERE person_id = ? ORDER BY id DESC",
                    new String[]{String.valueOf(personId)})) {
                while (cursor.moveToNext()) {
                    TransactionRecord record = new TransactionRecord();
                    record.id = cursor.getLong(0);
                    record.amountEur = cursor.getDouble(1);
                    record.amountDzd = cursor.isNull(2) ? null : cursor.getDouble(2);
                    record.rate = cursor.isNull(3) ? null : cursor.getDouble(3);
                    record.createdAt = cursor.getString(4);
                    record.kind = cursor.isNull(5) ? KIND_TO_RETURN : cursor.getString(5);
                    result.add(record);
                }
            }
            return result;
        }
    }
}
