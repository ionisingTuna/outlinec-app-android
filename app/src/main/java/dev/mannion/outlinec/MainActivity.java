package dev.mannion.outlinec;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

import dev.mannion.outlinec.Outline.Node;
import dev.mannion.outlinec.Outline.Row;

public class MainActivity extends Activity {

    private static final int BG = Color.rgb(18, 18, 20);
    private static final int PANEL = Color.rgb(30, 30, 34);
    private static final int FG = Color.rgb(224, 224, 230);
    private static final int DIM = Color.rgb(140, 140, 150);
    private static final int ACCENT = Color.rgb(94, 196, 175);
    private static final int SELECT_BG = Color.rgb(35, 56, 54);

    private Outline outline = new Outline();
    private List<Row> rows = Collections.emptyList();
    private Node selected = null;
    private BaseAdapter adapter;
    private EditText input;
    private Button undoDelete;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        TextView title = new TextView(this);
        title.setText("Outlinec");
        title.setTextColor(ACCENT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setPadding(dp(16), dp(12), dp(16), dp(12));
        title.setBackgroundColor(PANEL);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        ListView listView = new ListView(this);
        listView.setBackgroundColor(BG);
        listView.setDivider(null);
        listView.setDividerHeight(0);

        adapter = new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Row getItem(int i) { return rows.get(i); }
            @Override public long getItemId(int i) { return i; }

            @Override
            public View getView(int i, View convert, ViewGroup parentView) {
                LinearLayout row;
                TextView arrow;
                TextView label;
                if (convert instanceof LinearLayout && convert.getTag() instanceof TextView[]) {
                    row = (LinearLayout) convert;
                    TextView[] parts = (TextView[]) convert.getTag();
                    arrow = parts[0];
                    label = parts[1];
                } else {
                    row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    arrow = new TextView(MainActivity.this);
                    arrow.setTextSize(13);
                    arrow.setTextColor(ACCENT);
                    arrow.setGravity(Gravity.CENTER);
                    arrow.setMinWidth(dp(28));
                    arrow.setPadding(0, 0, 0, 0);
                    label = new TextView(MainActivity.this);
                    label.setTextSize(16);
                    label.setTextColor(FG);
                    label.setPadding(dp(4), dp(12), dp(16), dp(12));
                    row.addView(arrow, new LinearLayout.LayoutParams(dp(28), -1));
                    row.addView(label, new LinearLayout.LayoutParams(0, -2, 1f));
                    row.setTag(new TextView[]{arrow, label});
                }
                Row item = getItem(i);
                Node n = item.node;
                int depth = item.depth;
                row.setPadding(dp(12) + dp(22) * depth, 0, 0, 0);
                if (n.childCount() == 0) {
                    arrow.setText("•");
                    arrow.setTextColor(DIM);
                } else {
                    arrow.setText(n.isCollapsed() ? "▸" : "▾");
                    arrow.setTextColor(ACCENT);
                }
                label.setText(n.text());
                label.setTextColor(n == selected ? ACCENT : FG);
                row.setBackgroundColor(n == selected ? SELECT_BG : Color.TRANSPARENT);
                return row;
            }
        };
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((p, v, pos, id) -> {
            Node n = rows.get(pos).node;
            if (n == selected && outline.toggleCollapse(n)) {
                refresh();
                save();
            } else {
                selected = n;
                refresh();
            }
        });
        listView.setOnItemLongClickListener((p, v, pos, id) -> {
            selected = rows.get(pos).node;
            refresh();
            editSelected();
            return true;
        });

        TextView empty = new TextView(this);
        empty.setText("No items yet. Type below and tap Add.");
        empty.setTextColor(DIM);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24), dp(24), dp(24), dp(24));
        listView.setEmptyView(empty);

        LinearLayout listWrap = new LinearLayout(this);
        listWrap.addView(listView, new LinearLayout.LayoutParams(-1, -1));
        root.addView(listWrap, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setBackgroundColor(PANEL);
        buttons.setPadding(dp(8), dp(6), dp(8), dp(6));
        addOpButton(buttons, "◀ Out", v -> outdentSelected());
        addOpButton(buttons, "In ▶", v -> indentSelected());
        addOpButton(buttons, "Edit", v -> editSelected());
        addOpButton(buttons, "Delete", v -> deleteSelected());
        root.addView(buttons, new LinearLayout.LayoutParams(-1, -2));

        undoDelete = new Button(this);
        undoDelete.setAllCaps(false);
        undoDelete.setText("Undo delete");
        undoDelete.setVisibility(View.GONE);
        undoDelete.setOnClickListener(v -> {
            Node restored = outline.undoLeafDeletion();
            if (restored == null) return;
            selected = restored;
            refresh();
            save();
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).node == restored) { listView.smoothScrollToPosition(i); break; }
            }
            listView.announceForAccessibility("Item restored");
        });
        root.addView(undoDelete, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setBackgroundColor(PANEL);
        inputRow.setPadding(dp(8), dp(6), dp(8), dp(10));
        input = new EditText(this);
        input.setHint(selected == null ? "New top-level item" : "New child of selection");
        input.setTextColor(FG);
        input.setHintTextColor(DIM);
        input.setTextSize(16);
        input.setSingleLine(true);
        input.setPadding(dp(12), 0, dp(12), 0);
        inputRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));
        Button add = new Button(this);
        add.setText("Add");
        add.setOnClickListener(v -> addFromInput());
        inputRow.addView(add, new LinearLayout.LayoutParams(-2, -2));
        root.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);

        if (!load()) {
            seed();
            save();
        }
        refresh();
    }

    private void addOpButton(LinearLayout row, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void refresh() {
        rows = outline.visibleRows();
        undoDelete.setVisibility(outline.canUndoLeafDeletion() ? View.VISIBLE : View.GONE);
        input.setHint(selected == null ? "New top-level item" : "New child of selection");
        adapter.notifyDataSetChanged();
    }

    private void addFromInput() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) {
            return;
        }
        selected = outline.add(t, selected);
        input.setText("");
        refresh();
        save();
    }

    private Node requireSelection() {
        if (selected == null) {
            Toast.makeText(this, "Tap an item first", Toast.LENGTH_SHORT).show();
        }
        return selected;
    }

    private void indentSelected() {
        Node n = requireSelection();
        if (n == null) return;
        if (!outline.indent(n)) {
            Toast.makeText(this, "Needs an item above to indent under", Toast.LENGTH_SHORT).show();
            return;
        }
        refresh();
        save();
    }

    private void outdentSelected() {
        Node n = requireSelection();
        if (n == null) return;
        if (!outline.outdent(n)) {
            Toast.makeText(this, "Already top level", Toast.LENGTH_SHORT).show();
            return;
        }
        refresh();
        save();
    }

    private void editSelected() {
        Node n = requireSelection();
        if (n == null) return;
        EditText et = new EditText(this);
        et.setText(n.text());
        et.setTextColor(FG);
        et.setBackgroundColor(PANEL);
        et.setPadding(dp(16), dp(12), dp(16), dp(12));
        new AlertDialog.Builder(this)
                .setTitle("Edit item")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String t = et.getText().toString().trim();
                    if (!t.isEmpty()) {
                        outline.rename(n, t);
                        refresh();
                        save();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
        et.setSelection(et.getText().length());
    }

    private void deleteSelected() {
        Node n = requireSelection();
        if (n == null) return;
        Runnable doDelete = () -> {
            outline.delete(n);
            selected = null;
            refresh();
            save();
        };
        if (n.childCount() > 0) {
            new AlertDialog.Builder(this)
                    .setTitle("Delete item")
                    .setMessage("Delete this item and its " + n.childCount() + " sub-item(s)?")
                    .setPositiveButton("Delete", (d, w) -> doDelete.run())
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            doDelete.run();
        }
    }

    private void seed() {
        Node welcome = outline.add("Welcome to Outlinec", null);
        outline.add("Tap an item to select it", welcome);
        outline.add("Add creates a child of the selection", welcome);
        outline.add("Use Out / In to move items between levels", welcome);
        outline.add("Tap a selected item to collapse it", welcome);
        outline.add("Long-press to edit. Everything saves automatically.", welcome);
        outline.add("My first outline", null);
    }

    private File storeFile() {
        return new File(getFilesDir(), "outline.json");
    }

    private void save() {
        try {
            String json = outline.toJson();
            try (FileWriter writer = new FileWriter(storeFile())) {
                writer.write(json);
            }
        } catch (IOException | JSONException ignored) {
        }
    }

    private boolean load() {
        File file = storeFile();
        if (!file.exists()) return false;
        StringBuilder json = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) json.append(line);
            outline = Outline.fromJson(json.toString());
            return true;
        } catch (IOException | JSONException ignored) {
            return false;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }
}
