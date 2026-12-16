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

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int BG = Color.rgb(18, 18, 20);
    private static final int PANEL = Color.rgb(30, 30, 34);
    private static final int FG = Color.rgb(224, 224, 230);
    private static final int DIM = Color.rgb(140, 140, 150);
    private static final int ACCENT = Color.rgb(94, 196, 175);
    private static final int SELECT_BG = Color.rgb(35, 56, 54);

    static class Node {
        String text;
        final List<Node> children = new ArrayList<>();
        boolean collapsed = false;
        Node parent = null;
        Node(String t) { text = t; }
    }

    private final List<Node> roots = new ArrayList<>();
    private final List<Node> flat = new ArrayList<>();
    private final List<Integer> depths = new ArrayList<>();
    private Node selected = null;
    private BaseAdapter adapter;
    private EditText input;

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
            @Override public int getCount() { return flat.size(); }
            @Override public Object getItem(int i) { return flat.get(i); }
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
                Node n = flat.get(i);
                int depth = depths.get(i);
                row.setPadding(dp(12) + dp(22) * depth, 0, 0, 0);
                if (n.children.isEmpty()) {
                    arrow.setText("•");
                    arrow.setTextColor(DIM);
                } else {
                    arrow.setText(n.collapsed ? "▸" : "▾");
                    arrow.setTextColor(ACCENT);
                }
                label.setText(n.text);
                label.setTextColor(n == selected ? ACCENT : FG);
                row.setBackgroundColor(n == selected ? SELECT_BG : Color.TRANSPARENT);
                return row;
            }
        };
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((p, v, pos, id) -> {
            Node n = flat.get(pos);
            if (n == selected && !n.children.isEmpty()) {
                n.collapsed = !n.collapsed;
                refresh();
                save();
            } else {
                selected = n;
                refresh();
            }
        });
        listView.setOnItemLongClickListener((p, v, pos, id) -> {
            selected = flat.get(pos);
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

        load();
        if (roots.isEmpty()) {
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
        flat.clear();
        depths.clear();
        for (Node n : roots) {
            flatten(n, 0);
        }
        input.setHint(selected == null ? "New top-level item" : "New child of selection");
        adapter.notifyDataSetChanged();
    }

    private void flatten(Node n, int depth) {
        flat.add(n);
        depths.add(depth);
        if (!n.collapsed) {
            for (Node c : n.children) {
                flatten(c, depth + 1);
            }
        }
    }

    private void addFromInput() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) {
            return;
        }
        Node n = new Node(t);
        if (selected != null) {
            n.parent = selected;
            selected.children.add(n);
            selected.collapsed = false;
        } else {
            roots.add(n);
        }
        input.setText("");
        selected = n;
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
        List<Node> siblings = n.parent == null ? roots : n.parent.children;
        int idx = siblings.indexOf(n);
        if (idx <= 0) {
            Toast.makeText(this, "Needs an item above to indent under", Toast.LENGTH_SHORT).show();
            return;
        }
        Node newParent = siblings.get(idx - 1);
        siblings.remove(idx);
        n.parent = newParent;
        newParent.children.add(n);
        newParent.collapsed = false;
        refresh();
        save();
    }

    private void outdentSelected() {
        Node n = requireSelection();
        if (n == null) return;
        if (n.parent == null) {
            Toast.makeText(this, "Already top level", Toast.LENGTH_SHORT).show();
            return;
        }
        Node p = n.parent;
        List<Node> pSiblings = p.parent == null ? roots : p.parent.children;
        int pIdx = pSiblings.indexOf(p);
        p.children.remove(n);
        n.parent = p.parent;
        pSiblings.add(pIdx + 1, n);
        refresh();
        save();
    }

    private void editSelected() {
        Node n = requireSelection();
        if (n == null) return;
        EditText et = new EditText(this);
        et.setText(n.text);
        et.setTextColor(FG);
        et.setBackgroundColor(PANEL);
        et.setPadding(dp(16), dp(12), dp(16), dp(12));
        int pad = dp(20);
        new AlertDialog.Builder(this)
                .setTitle("Edit item")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> {
                    String t = et.getText().toString().trim();
                    if (!t.isEmpty()) {
                        n.text = t;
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
            List<Node> siblings = n.parent == null ? roots : n.parent.children;
            siblings.remove(n);
            selected = null;
            refresh();
            save();
        };
        if (!n.children.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle("Delete item")
                    .setMessage("Delete this item and its " + n.children.size() + " sub-item(s)?")
                    .setPositiveButton("Delete", (d, w) -> doDelete.run())
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            doDelete.run();
        }
    }

    private void seed() {
        Node welcome = new Node("Welcome to Outlinec");
        welcome.children.add(new Node("Tap an item to select it"));
        welcome.children.add(new Node("Add creates a child of the selection"));
        welcome.children.add(new Node("Use Out / In to move items between levels"));
        welcome.children.add(new Node("Tap a selected item to collapse it"));
        welcome.children.add(new Node("Long-press to edit. Everything saves automatically."));
        roots.add(welcome);
        roots.add(new Node("My first outline"));
        for (Node r : roots) {
            for (Node c : r.children) c.parent = r;
        }
    }

    private File storeFile() {
        return new File(getFilesDir(), "outline.json");
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (Node n : roots) {
            arr.put(toJson(n));
        }
        try (FileWriter w = new FileWriter(storeFile())) {
            w.write(arr.toString());
        } catch (Exception ignored) {
        }
    }

    private static JSONObject toJson(Node n) {
        JSONObject o = new JSONObject();
        try {
            o.put("text", n.text);
            o.put("collapsed", n.collapsed);
            JSONArray kids = new JSONArray();
            for (Node c : n.children) {
                kids.put(toJson(c));
            }
            o.put("children", kids);
        } catch (JSONException ignored) {
        }
        return o;
    }

    private void load() {
        roots.clear();
        File f = storeFile();
        if (!f.exists()) return;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                roots.add(fromJson(arr.getJSONObject(i), null));
            }
        } catch (Exception ignored) {
        }
    }

    private static Node fromJson(JSONObject o, Node parent) throws JSONException {
        Node n = new Node(o.optString("text", ""));
        n.parent = parent;
        n.collapsed = o.optBoolean("collapsed", false);
        JSONArray kids = o.optJSONArray("children");
        if (kids != null) {
            for (int i = 0; i < kids.length(); i++) {
                n.children.add(fromJson(kids.getJSONObject(i), n));
            }
        }
        return n;
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }
}
