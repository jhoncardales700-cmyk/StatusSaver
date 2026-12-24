package com.statussaver.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_PICK_FOLDER = 4101;
    private static final String PREFS = "status_saver_settings";
    private static final String PREF_TREE_URI = "whatsapp_status_tree_uri";

    private static final int BG = Color.rgb(7, 19, 15);
    private static final int SURFACE = Color.rgb(16, 32, 25);
    private static final int SURFACE_2 = Color.rgb(23, 42, 33);
    private static final int GREEN = Color.rgb(37, 211, 102);
    private static final int WHITE = Color.rgb(244, 247, 245);
    private static final int MUTED = Color.rgb(154, 174, 163);
    private static final int RED = Color.rgb(255, 113, 113);

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<StatusItem> recentStatuses = new ArrayList<>();
    private final List<StatusItem> savedStatuses = new ArrayList<>();

    private LinearLayout appRoot;
    private LinearLayout header;
    private TextView headerTitle;
    private TextView headerAction;
    private LinearLayout body;
    private ScrollView scrollView;
    private Uri sourceTreeUri;
    private String activeTab = "home";
    private boolean isRefreshing = false;
    private String lastLoadError = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String savedUri = prefs.getString(PREF_TREE_URI, null);
        if (!TextUtils.isEmpty(savedUri)) {
            try {
                sourceTreeUri = Uri.parse(savedUri);
            } catch (Exception ignored) {
                sourceTreeUri = null;
            }
        }

        buildShell();
        showTab("home");
        if (sourceTreeUri != null) refreshStatuses();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void buildShell() {
        appRoot = new LinearLayout(this);
        appRoot.setOrientation(LinearLayout.VERTICAL);
        appRoot.setBackgroundColor(BG);
        appRoot.setFitsSystemWindows(true);

        header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(16), dp(20), dp(12));
        header.setOrientation(LinearLayout.HORIZONTAL);
        headerTitle = new TextView(this);
        headerTitle.setTextColor(WHITE);
        headerTitle.setTextSize(23);
        headerTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(headerTitle, new LinearLayout.LayoutParams(0, dp(42), 1));
        headerAction = new TextView(this);
        headerAction.setTextColor(GREEN);
        headerAction.setTextSize(14);
        headerAction.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        headerAction.setGravity(Gravity.CENTER);
        headerAction.setPadding(dp(10), 0, dp(4), 0);
        header.addView(headerAction, new LinearLayout.LayoutParams(-2, dp(42)));

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(4), dp(18), dp(22));
        scrollView.addView(body, new ScrollView.LayoutParams(-1, -2));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(dp(8), dp(8), dp(8), dp(8));
        bottom.setBackground(roundRect(SURFACE, dp(20)));
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(-1, dp(68));
        bottomParams.setMargins(dp(12), dp(4), dp(12), dp(10));
        bottom.addView(navButton("⌂", "Estados", "home"), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("▣", "Guardados", "saved"), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("⚙", "Ajustes", "settings"), new LinearLayout.LayoutParams(0, -1, 1));

        appRoot.addView(header, new LinearLayout.LayoutParams(-1, -2));
        appRoot.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1));
        appRoot.addView(bottom, bottomParams);
        setContentView(appRoot);
    }

    private View navButton(String symbol, String label, String tab) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        TextView icon = new TextView(this);
        icon.setText(symbol);
        icon.setTextSize(21);
        icon.setGravity(Gravity.CENTER);
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(11);
        text.setGravity(Gravity.CENTER);
        box.addView(icon);
        box.addView(text);
        box.setOnClickListener(v -> showTab(tab));
        box.setTag(tab);
        updateNavItem(box, tab.equals(activeTab));
        return box;
    }

    private void updateNavItem(View view, boolean selected) {
        if (!(view instanceof LinearLayout)) return;
        LinearLayout box = (LinearLayout) view;
        int color = selected ? GREEN : MUTED;
        for (int i = 0; i < box.getChildCount(); i++) {
            View child = box.getChildAt(i);
            if (child instanceof TextView) ((TextView) child).setTextColor(color);
        }
    }

    private void showTab(String tab) {
        activeTab = tab;
        for (int i = 0; i < appRoot.getChildCount(); i++) {
            View child = appRoot.getChildAt(i);
            if (child instanceof LinearLayout && child != header && child != body) {
                LinearLayout nav = (LinearLayout) child;
                for (int j = 0; j < nav.getChildCount(); j++) {
                    View item = nav.getChildAt(j);
                    Object tag = item.getTag();
                    updateNavItem(item, tab.equals(tag));
                }
            }
        }

        body.removeAllViews();
        if ("home".equals(tab)) {
            headerTitle.setText("Status Saver");
            headerAction.setText("↻  Actualizar");
            headerAction.setVisibility(View.VISIBLE);
            headerAction.setOnClickListener(v -> refreshStatuses());
            renderHome();
        } else if ("saved".equals(tab)) {
            headerTitle.setText("Mis guardados");
            headerAction.setText("↻  Actualizar");
            headerAction.setVisibility(View.VISIBLE);
            headerAction.setOnClickListener(v -> refreshSaved());
            renderSaved();
        } else {
            headerTitle.setText("Ajustes");
            headerAction.setText("");
            headerAction.setVisibility(View.GONE);
            renderSettings();
        }
        scrollView.scrollTo(0, 0);
    }

    private void renderHome() {
        addText(body, "Guarda tus momentos favoritos", 14, MUTED, false, dp(2), dp(16));

        if (sourceTreeUri == null) {
            addSetupCard();
            return;
        }

        if (isRefreshing) {
            LinearLayout loading = cardColumn();
            ProgressBar progress = new ProgressBar(this);
            progress.setIndeterminate(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(36), dp(36));
            p.gravity = Gravity.CENTER;
            loading.addView(progress, p);
            TextView label = addText(loading, "Buscando estados disponibles…", 14, MUTED, false, 0, dp(10));
            label.setGravity(Gravity.CENTER);
            body.addView(loading);
            return;
        }

        if (lastLoadError != null) {
            addInfoCard("No se pudieron leer los estados", lastLoadError, "Volver a elegir carpeta", this::chooseFolder);
            return;
        }

        List<StatusItem> images = new ArrayList<>();
        List<StatusItem> videos = new ArrayList<>();
        for (StatusItem item : recentStatuses) {
            if (item.video) videos.add(item); else images.add(item);
        }

        addSectionTitle("Imágenes recientes", images.size());
        if (images.isEmpty()) addEmptyLine("No hay imágenes disponibles.");
        else for (StatusItem item : images) body.addView(createStatusCard(item, false));

        addSectionTitle("Videos recientes", videos.size());
        if (videos.isEmpty()) addEmptyLine("No hay videos disponibles.");
        else for (StatusItem item : videos) body.addView(createStatusCard(item, false));

        if (recentStatuses.isEmpty()) {
            addInfoCard("Todavía no hay estados", "Abre primero los estados en WhatsApp y vuelve aquí para actualizar. Los estados desaparecen cuando WhatsApp los elimina o caducan.", "Revisar carpeta", this::chooseFolder);
        } else {
            addText(body, "Los estados se leen desde la carpeta que autorizaste. No se accede a tus chats ni conversaciones.", 12, MUTED, false, dp(8), dp(12));
        }
    }

    private void addSetupCard() {
        LinearLayout card = cardColumn();
        TextView icon = addText(card, "▣", 42, GREEN, true, 0, dp(4));
        icon.setGravity(Gravity.CENTER);
        TextView title = addText(card, "Conecta la carpeta de estados", 19, WHITE, true, 0, dp(6));
        title.setGravity(Gravity.CENTER);
        TextView detail = addText(card, "Autoriza el acceso a la carpeta .Statuses de WhatsApp para mostrar solamente los estados que ya estén guardados localmente en tu teléfono.", 13, MUTED, false, 0, dp(16));
        detail.setGravity(Gravity.CENTER);
        Button choose = primaryButton("Seleccionar carpeta de estados");
        choose.setOnClickListener(v -> chooseFolder());
        card.addView(choose, matchWrap());
        body.addView(card);
        addText(body, "Ruta habitual en Android 11 o superior:\nAlmacenamiento interno / Android / media / com.whatsapp / WhatsApp / Media / .Statuses\n\nEn algunos teléfonos puedes seleccionar la carpeta Media y la aplicación buscará .Statuses dentro de ella.", 12, MUTED, false, dp(8), dp(10));
    }

    private void addSectionTitle(String title, int count) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(18), 0, dp(10));
        TextView heading = addText(row, title, 17, WHITE, true, 0, 0);
        row.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = addText(row, String.valueOf(count), 12, GREEN, true, 0, 0);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        badge.setBackground(roundRect(SURFACE_2, dp(20)));
        row.addView(badge);
        body.addView(row);
    }

    private void addEmptyLine(String message) {
        TextView empty = addText(body, message, 13, MUTED, false, 0, dp(4));
        empty.setPadding(dp(14), dp(12), dp(14), dp(12));
        empty.setBackground(roundRect(SURFACE, dp(14)));
    }

    private View createStatusCard(StatusItem item, boolean isSaved) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        card.setBackground(roundRect(SURFACE, dp(18)));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(10);

        FrameLayout previewFrame = new FrameLayout(this);
        previewFrame.setBackground(roundRect(SURFACE_2, dp(12)));
        ImageView thumbnail = new ImageView(this);
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (item.thumbnail != null) thumbnail.setImageBitmap(item.thumbnail);
        else thumbnail.setImageDrawable(null);
        previewFrame.addView(thumbnail, new FrameLayout.LayoutParams(-1, -1));
        if (item.video) {
            TextView play = new TextView(this);
            play.setText("▶");
            play.setTextColor(WHITE);
            play.setTextSize(20);
            play.setGravity(Gravity.CENTER);
            play.setBackground(roundRect(0x99000000, dp(40)));
            FrameLayout.LayoutParams playParams = new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER);
            previewFrame.addView(play, playParams);
        }
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(94), dp(112));
        card.addView(previewFrame, imageParams);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(12), 0, 0, 0);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(0, -2, 1);
        card.addView(details, detailsParams);

        TextView name = addText(details, item.name, 13, WHITE, true, 0, dp(4));
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        addText(details, (item.video ? "VIDEO" : "IMAGEN") + " · " + formatDate(item.modified), 10, MUTED, true, 0, dp(7));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        Button primary;
        if (isSaved) {
            primary = smallButton("Eliminar", true);
            primary.setOnClickListener(v -> confirmDelete(item));
        } else {
            primary = smallButton("Guardar", true);
            primary.setOnClickListener(v -> saveStatus(item));
        }
        Button share = smallButton("Compartir", false);
        share.setOnClickListener(v -> shareItem(item));
        Button view = smallButton("Ver", false);
        view.setOnClickListener(v -> openViewer(item));
        actions.addView(primary, new LinearLayout.LayoutParams(0, dp(36), 1));
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(0, dp(36), 1);
        shareParams.leftMargin = dp(5);
        actions.addView(share, shareParams);
        LinearLayout.LayoutParams viewParams = new LinearLayout.LayoutParams(0, dp(36), 1);
        viewParams.leftMargin = dp(5);
        actions.addView(view, viewParams);
        details.addView(actions);

        card.setOnClickListener(v -> openViewer(item));
        card.setLayoutParams(cardParams);
        return card;
    }

    private void renderSaved() {
        addText(body, "Tus imágenes y videos guardados en el teléfono", 13, MUTED, false, dp(2), dp(14));
        TextView loadingText = addText(body, "Actualizando biblioteca…", 13, MUTED, false, 0, dp(12));
        loadingText.setVisibility(View.GONE);
        loadSavedInBackground();
        if (savedStatuses.isEmpty()) {
            addInfoCard("Tu biblioteca está vacía", "Cuando guardes un estado, aparecerá aquí y también en la galería del teléfono.", "Ir a estados", () -> showTab("home"));
        } else {
            for (StatusItem item : savedStatuses) body.addView(createStatusCard(item, true));
        }
    }

    private void renderSettings() {
        addText(body, "Acceso y almacenamiento", 13, MUTED, false, dp(2), dp(10));
        LinearLayout folderCard = cardColumn();
        addText(folderCard, "Carpeta de WhatsApp", 16, WHITE, true, 0, dp(6));
        String selected = sourceTreeUri == null ? "No seleccionada" : "Carpeta autorizada";
        addText(folderCard, selected, 13, sourceTreeUri == null ? MUTED : GREEN, true, 0, dp(12));
        Button change = primaryButton(sourceTreeUri == null ? "Seleccionar carpeta" : "Cambiar carpeta");
        change.setOnClickListener(v -> chooseFolder());
        folderCard.addView(change, matchWrap());
        body.addView(folderCard);

        LinearLayout help = cardColumn();
        addText(help, "Cómo habilitar el acceso", 16, WHITE, true, 0, dp(8));
        addText(help, "1. En WhatsApp, abre los estados que quieras guardar.\n2. Regresa a Status Saver y toca Seleccionar carpeta.\n3. En el selector de Android, entra en la carpeta de WhatsApp y elige .Statuses.\n4. Pulsa ‘Usar esta carpeta’ y confirma el permiso.\n\nRuta frecuente: Android/media/com.whatsapp/WhatsApp/Media/.Statuses. En algunas versiones antiguas: WhatsApp/Media/.Statuses.", 13, MUTED, false, 0, dp(2));
        body.addView(help);

        LinearLayout privacy = cardColumn();
        addText(privacy, "Privacidad", 16, WHITE, true, 0, dp(8));
        addText(privacy, "La aplicación solo puede leer la carpeta que tú autorizas. No solicita acceso a conversaciones, contactos ni mensajes de WhatsApp. Si Android o el proveedor de archivos oculta .Statuses, el selector puede no permitir acceder a ella; la aplicación te avisará y no mostrará archivos inventados.", 13, MUTED, false, 0, dp(2));
        body.addView(privacy);

        Button rate = secondaryButton("★  Calificar aplicación");
        rate.setOnClickListener(v -> rateApplication());
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(12);
        body.addView(rate, p);

        Button shareApp = secondaryButton("Compartir Status Saver");
        shareApp.setOnClickListener(v -> shareApplication());
        LinearLayout.LayoutParams p2 = matchWrap();
        p2.topMargin = dp(8);
        body.addView(shareApp, p2);

        addText(body, "Status Saver · Versión 1.0.0", 11, MUTED, false, dp(18), dp(8));
    }

    private void addInfoCard(String title, String message, String buttonText, Runnable action) {
        LinearLayout card = cardColumn();
        TextView symbol = addText(card, "ⓘ", 34, GREEN, true, 0, dp(4));
        symbol.setGravity(Gravity.CENTER);
        TextView heading = addText(card, title, 17, WHITE, true, 0, dp(6));
        heading.setGravity(Gravity.CENTER);
        TextView detail = addText(card, message, 13, MUTED, false, 0, dp(14));
        detail.setGravity(Gravity.CENTER);
        Button button = primaryButton(buttonText);
        button.setOnClickListener(v -> action.run());
        card.addView(button, matchWrap());
        body.addView(card);
    }

    private void chooseFolder() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            if (android.os.Build.VERSION.SDK_INT >= 26 && sourceTreeUri != null) {
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, sourceTreeUri);
            }
            startActivityForResult(intent, REQUEST_PICK_FOLDER);
        } catch (Exception e) {
            toast("No se pudo abrir el selector de carpetas.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_FOLDER || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri newUri = data.getData();
        int takeFlags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            getContentResolver().takePersistableUriPermission(newUri, takeFlags);
        } catch (Exception e) {
            toast("Android no permitió conservar el permiso. Vuelve a seleccionar la carpeta.");
            return;
        }
        if (sourceTreeUri != null && !sourceTreeUri.equals(newUri)) {
            try { getContentResolver().releasePersistableUriPermission(sourceTreeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION); }
            catch (Exception ignored) { }
        }
        sourceTreeUri = newUri;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(PREF_TREE_URI, newUri.toString()).apply();
        lastLoadError = null;
        showTab("home");
        refreshStatuses();
    }

    private void refreshStatuses() {
        if (sourceTreeUri == null) {
            showTab("home");
            return;
        }
        if (isRefreshing) return;
        isRefreshing = true;
        lastLoadError = null;
        if (!"home".equals(activeTab)) showTab("home"); else renderHome();
        final Uri tree = sourceTreeUri;
        io.execute(() -> {
            List<StatusItem> found = new ArrayList<>();
            String error = null;
            try {
                String folderId = findStatusesFolder(tree);
                if (folderId == null) {
                    error = "No se encontró la carpeta .Statuses dentro de la carpeta elegida. Selecciona directamente .Statuses o la carpeta Media. Si Android no muestra archivos ocultos, el proveedor de archivos puede impedir el acceso.";
                } else {
                    List<DocumentEntry> entries = listChildren(tree, folderId);
                    for (DocumentEntry entry : entries) {
                        if (entry.directory) continue;
                        boolean video = isVideoFile(entry.name, entry.mimeType);
                        boolean image = isImageFile(entry.name, entry.mimeType);
                        if (!video && !image) continue;
                        Uri fileUri = DocumentsContract.buildDocumentUriUsingTree(tree, entry.documentId);
                        StatusItem item = new StatusItem(entry.name, entry.mimeType, video, fileUri, entry.modified, false);
                        item.thumbnail = loadThumbnail(item.uri, item.video);
                        found.add(item);
                    }
                    Collections.sort(found, (a, b) -> Long.compare(b.modified, a.modified));
                }
            } catch (SecurityException e) {
                error = "El permiso de la carpeta ya no está disponible. Vuelve a seleccionarla en Ajustes.";
            } catch (Exception e) {
                error = "No fue posible leer esa carpeta. Comprueba que WhatsApp siga instalado y vuelve a autorizar el acceso.";
            }
            final String finalError = error;
            final List<StatusItem> finalFound = found;
            runOnUiThread(() -> {
                recentStatuses.clear();
                recentStatuses.addAll(finalFound);
                lastLoadError = finalError;
                isRefreshing = false;
                if ("home".equals(activeTab)) renderHome();
                if (finalError != null) toast("No se pudieron cargar los estados.");
            });
        });
    }

    private String findStatusesFolder(Uri treeUri) throws Exception {
        String rootId = DocumentsContract.getTreeDocumentId(treeUri);
        if (rootId == null) return null;
        String last = rootId;
        int colon = last.lastIndexOf(':');
        if (colon >= 0) last = last.substring(colon + 1);
        int slash = last.lastIndexOf('/');
        String finalName = slash >= 0 ? last.substring(slash + 1) : last;
        if (".Statuses".equalsIgnoreCase(finalName)) return rootId;

        ArrayDeque<FolderDepth> queue = new ArrayDeque<>();
        queue.add(new FolderDepth(rootId, 0));
        int scanned = 0;
        while (!queue.isEmpty() && scanned < 250) {
            FolderDepth current = queue.removeFirst();
            if (current.depth >= 5) continue;
            for (DocumentEntry entry : listChildren(treeUri, current.id)) {
                scanned++;
                if (!entry.directory) continue;
                if (".Statuses".equalsIgnoreCase(entry.name)) return entry.documentId;
                if (current.depth < 4) {
                    queue.addLast(new FolderDepth(entry.documentId, current.depth + 1));
                }
                if (scanned >= 250) break;
            }
        }
        return null;
    }

    private List<DocumentEntry> listChildren(Uri treeUri, String parentId) throws Exception {
        List<DocumentEntry> result = new ArrayList<>();
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        String[] projection = new String[] {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
        };
        try (Cursor cursor = getContentResolver().query(childrenUri, projection, null, null, null)) {
            if (cursor == null) return result;
            int idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
            int nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
            int mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE);
            int modifiedIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED);
            while (cursor.moveToNext()) {
                String id = idIndex >= 0 ? cursor.getString(idIndex) : null;
                String name = nameIndex >= 0 ? cursor.getString(nameIndex) : null;
                String mime = mimeIndex >= 0 ? cursor.getString(mimeIndex) : "";
                long modified = modifiedIndex >= 0 ? cursor.getLong(modifiedIndex) : 0L;
                if (id == null || name == null) continue;
                boolean directory = DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
                result.add(new DocumentEntry(id, name, mime, modified, directory));
            }
        }
        return result;
    }

    private void saveStatus(StatusItem item) {
        Toast.makeText(this, "Guardando archivo…", Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            Uri destination = null;
            try {
                String extension = getExtension(item.name);
                String baseName = sanitizeName(removeExtension(item.name));
                if (baseName.isEmpty()) baseName = "Estado";
                String outputName = "Status_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + "_" + baseName + extension;
                String mime = item.mimeType;
                if (TextUtils.isEmpty(mime) || "application/octet-stream".equals(mime)) mime = item.video ? "video/mp4" : mimeFromExtension(extension);
                String relativePath = item.video
                        ? Environment.DIRECTORY_MOVIES + "/Status Saver/"
                        : Environment.DIRECTORY_PICTURES + "/Status Saver/";
                Uri collection = item.video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, outputName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                destination = getContentResolver().insert(collection, values);
                if (destination == null) throw new IllegalStateException("Android no creó el archivo de destino.");

                try (InputStream input = getContentResolver().openInputStream(item.uri);
                     OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
                    if (input == null || output == null) throw new IllegalStateException("No se pudo abrir el archivo de origen o destino.");
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                    output.flush();
                }
                ContentValues publish = new ContentValues();
                publish.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(destination, publish, null, null);
                runOnUiThread(() -> {
                    toast("Estado guardado en " + (item.video ? "Movies/Status Saver" : "Pictures/Status Saver"));
                    if ("saved".equals(activeTab)) refreshSaved();
                });
            } catch (Exception e) {
                if (destination != null) {
                    try { getContentResolver().delete(destination, null, null); } catch (Exception ignored) { }
                }
                runOnUiThread(() -> toast("No se pudo guardar el estado. Comprueba el espacio disponible e inténtalo otra vez."));
            }
        });
    }

    private void refreshSaved() {
        loadSavedInBackground();
    }

    private void loadSavedInBackground() {
        io.execute(() -> {
            List<StatusItem> result = new ArrayList<>();
            try {
                querySavedCollection(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/Status Saver/", false, result);
                querySavedCollection(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/Status Saver/", true, result);
                Collections.sort(result, (a, b) -> Long.compare(b.modified, a.modified));
                for (StatusItem item : result) item.thumbnail = loadThumbnail(item.uri, item.video);
            } catch (Exception ignored) { }
            runOnUiThread(() -> {
                savedStatuses.clear();
                savedStatuses.addAll(result);
                if ("saved".equals(activeTab)) {
                    body.removeAllViews();
                    addText(body, "Tus imágenes y videos guardados en el teléfono", 13, MUTED, false, dp(2), dp(14));
                    if (savedStatuses.isEmpty()) {
                        addInfoCard("Tu biblioteca está vacía", "Cuando guardes un estado, aparecerá aquí y también en la galería del teléfono.", "Ir a estados", () -> showTab("home"));
                    } else {
                        for (StatusItem item : savedStatuses) body.addView(createStatusCard(item, true));
                    }
                }
            });
        });
    }

    private void querySavedCollection(Uri collection, String relativePath, boolean video, List<StatusItem> output) {
        String[] projection = new String[] {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.RELATIVE_PATH
        };
        String selection = MediaStore.MediaColumns.RELATIVE_PATH + "=?";
        try (Cursor cursor = getContentResolver().query(collection, projection, selection, new String[] { relativePath }, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (cursor == null) return;
            int idIndex = cursor.getColumnIndex(MediaStore.MediaColumns._ID);
            int nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeIndex = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            int dateIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED);
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idIndex);
                String name = cursor.getString(nameIndex);
                String mime = mimeIndex >= 0 ? cursor.getString(mimeIndex) : (video ? "video/mp4" : "image/jpeg");
                long date = dateIndex >= 0 ? cursor.getLong(dateIndex) : 0L;
                Uri uri = ContentUris.withAppendedId(collection, id);
                output.add(new StatusItem(name, mime, video, uri, date * 1000L, true));
            }
        }
    }

    private void confirmDelete(StatusItem item) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar archivo")
                .setMessage("¿Quieres eliminar " + item.name + " de Status Saver y de la galería del teléfono?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> deleteSaved(item))
                .show();
    }

    private void deleteSaved(StatusItem item) {
        io.execute(() -> {
            boolean deleted = false;
            try { deleted = getContentResolver().delete(item.uri, null, null) > 0; }
            catch (Exception ignored) { }
            final boolean success = deleted;
            runOnUiThread(() -> {
                toast(success ? "Archivo eliminado." : "No se pudo eliminar el archivo.");
                refreshSaved();
            });
        });
    }

    private void shareItem(StatusItem item) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(TextUtils.isEmpty(item.mimeType) ? (item.video ? "video/*" : "image/*") : item.mimeType);
            send.putExtra(Intent.EXTRA_STREAM, item.uri);
            send.setClipData(ClipData.newUri(getContentResolver(), item.name, item.uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "Compartir estado"));
        } catch (Exception e) {
            toast("No se pudo compartir este archivo.");
        }
    }

    private void openViewer(StatusItem item) {
        try {
            Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            if (item.video) {
                VideoView videoView = new VideoView(this);
                videoView.setBackgroundColor(Color.BLACK);
                MediaController controls = new MediaController(this);
                controls.setAnchorView(videoView);
                videoView.setMediaController(controls);
                videoView.setVideoURI(item.uri);
                dialog.setContentView(videoView);
                dialog.setCancelable(true);
                dialog.setOnDismissListener(d -> {
                    try { videoView.stopPlayback(); } catch (Exception ignored) { }
                });
                dialog.show();
                Window window = dialog.getWindow();
                if (window != null) window.setLayout(-1, -1);
                videoView.start();
            } else {
                ImageView image = new ImageView(this);
                image.setBackgroundColor(Color.BLACK);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                Bitmap bitmap = decodeBitmap(item.uri, 1800);
                if (bitmap != null) image.setImageBitmap(bitmap);
                else {
                    toast("No se pudo abrir esta imagen.");
                    return;
                }
                dialog.setContentView(image);
                dialog.setCancelable(true);
                dialog.show();
                Window window = dialog.getWindow();
                if (window != null) window.setLayout(-1, -1);
                image.setOnClickListener(v -> dialog.dismiss());
            }
        } catch (Exception e) {
            toast("No se pudo abrir este archivo.");
        }
    }

    private Bitmap loadThumbnail(Uri uri, boolean video) {
        if (video) {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            try {
                retriever.setDataSource(this, uri);
                return retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            } catch (Exception ignored) {
                return null;
            } finally {
                try { retriever.release(); } catch (Exception ignored) { }
            }
        }
        return decodeBitmap(uri, 360);
    }

    private Bitmap decodeBitmap(Uri uri, int maxDimension) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(input, null, bounds);
            int sample = 1;
            int largest = Math.max(bounds.outWidth, bounds.outHeight);
            while (largest / sample > maxDimension && sample < 32) sample *= 2;
            try (InputStream second = getContentResolver().openInputStream(uri)) {
                if (second == null) return null;
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeStream(second, null, options);
            }
        } catch (Exception e) {
            return null;
        }
    }

    private void rateApplication() {
        Uri market = Uri.parse("market://details?id=" + getPackageName());
        Intent intent = new Intent(Intent.ACTION_VIEW, market);
        try {
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName())));
            } catch (Exception ignored) {
                toast("La aplicación todavía no está publicada en Google Play.");
            }
        }
    }

    private void shareApplication() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, "Prueba Status Saver – Guardar Estados.");
        try { startActivity(Intent.createChooser(send, "Compartir aplicación")); }
        catch (Exception e) { toast("No se pudo abrir el menú para compartir."); }
    }

    private boolean isVideoFile(String name, String mime) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return (mime != null && mime.startsWith("video/")) || n.endsWith(".mp4") || n.endsWith(".3gp") || n.endsWith(".mkv") || n.endsWith(".webm") || n.endsWith(".mov");
    }

    private boolean isImageFile(String name, String mime) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return (mime != null && mime.startsWith("image/")) || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp") || n.endsWith(".gif");
    }

    private String mimeFromExtension(String extension) {
        String ext = extension.toLowerCase(Locale.ROOT);
        if (ext.equals(".png")) return "image/png";
        if (ext.equals(".webp")) return "image/webp";
        if (ext.equals(".gif")) return "image/gif";
        if (ext.equals(".3gp")) return "video/3gpp";
        if (ext.equals(".mkv")) return "video/x-matroska";
        if (ext.equals(".webm")) return "video/webm";
        if (ext.equals(".mov")) return "video/quicktime";
        return ext.equals(".mp4") ? "video/mp4" : "image/jpeg";
    }

    private String getExtension(String filename) {
        if (filename == null) return ".jpg";
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot) : ".jpg";
    }

    private String removeExtension(String filename) {
        int dot = filename == null ? -1 : filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : (filename == null ? "Estado" : filename);
    }

    private String sanitizeName(String value) {
        return value.replaceAll("[^a-zA-Z0-9._-]", "_").replaceAll("_+", "_");
    }

    private String formatDate(long time) {
        if (time <= 0) return "Fecha no disponible";
        return new SimpleDateFormat("dd/MM · HH:mm", Locale.getDefault()).format(new Date(time));
    }

    private LinearLayout cardColumn() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(roundRect(SURFACE, dp(20)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        card.setLayoutParams(p);
        return card;
    }

    private TextView addText(LinearLayout parent, String text, int size, int color, boolean bold, int top, int bottom) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = top;
        p.bottomMargin = bottom;
        parent.addView(view, p);
        return view;
    }

    private Button primaryButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.rgb(4, 30, 17));
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(roundRect(GREEN, dp(14)));
        button.setPadding(dp(12), 0, dp(12), 0);
        return button;
    }

    private Button secondaryButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(GREEN);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setBackground(roundRect(SURFACE_2, dp(14)));
        return button;
    }

    private Button smallButton(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(9);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(2), 0, dp(2), 0);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? Color.rgb(4, 30, 17) : GREEN);
        button.setBackground(roundRect(primary ? GREEN : SURFACE_2, dp(10)));
        return button;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static class DocumentEntry {
        final String documentId;
        final String name;
        final String mimeType;
        final long modified;
        final boolean directory;
        DocumentEntry(String documentId, String name, String mimeType, long modified, boolean directory) {
            this.documentId = documentId;
            this.name = name;
            this.mimeType = mimeType;
            this.modified = modified;
            this.directory = directory;
        }
    }

    private static class FolderDepth {
        final String id;
        final int depth;
        FolderDepth(String id, int depth) { this.id = id; this.depth = depth; }
    }

    private static class StatusItem {
        final String name;
        final String mimeType;
        final boolean video;
        final Uri uri;
        final long modified;
        final boolean saved;
        Bitmap thumbnail;
        StatusItem(String name, String mimeType, boolean video, Uri uri, long modified, boolean saved) {
            this.name = name == null ? "Estado" : name;
            this.mimeType = mimeType == null ? "" : mimeType;
            this.video = video;
            this.uri = uri;
            this.modified = modified;
            this.saved = saved;
        }
    }
}
